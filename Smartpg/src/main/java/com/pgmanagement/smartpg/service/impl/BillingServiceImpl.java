package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.billing.*;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.entity.enums.NotificationType;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.repository.*;
import com.pgmanagement.smartpg.service.BillingService;
import com.pgmanagement.smartpg.service.billing.InvoiceChargeStrategy;
import com.pgmanagement.smartpg.service.billing.InvoicePaymentSettlementHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingServiceImpl implements BillingService {

    private final BedAllocationRepository bedAllocationRepository;
    private final RentInvoiceRepository rentInvoiceRepository;
    private final PaymentRepository paymentRepository;
    private final BedRepository bedRepository;
    private final InAppNotificationRepository inAppNotificationRepository;
    private final List<InvoiceChargeStrategy> chargeStrategies;
    private final InvoicePaymentSettlementHelper settlementHelper;

    @Override
    @Transactional
    public List<RentInvoiceResponse> generateMonthlyInvoices(GenerateInvoicesRequest request) {
        List<BedAllocation> activeAllocations = findActiveAllocationsOrThrow();
        List<RentInvoice> createdInvoices = new ArrayList<>();
        int sequence = (int) rentInvoiceRepository.count() + 1;

        for (BedAllocation alloc : activeAllocations) {
            if (!isAlreadyBilled(alloc.getId(), request.getBillingMonth())) {
                RentInvoice invoice = buildInvoice(alloc, request, sequence++);
                RentInvoice savedInvoice = rentInvoiceRepository.save(invoice);
                createdInvoices.add(savedInvoice);
                dispatchBillGeneratedNotificationSafely(savedInvoice);
            }
        }
        return createdInvoices.stream().map(this::toInvoiceResponse).toList();
    }

    @Override
    @Transactional
    public RentInvoiceResponse recordPayment(RecordPaymentRequest request) {
        RentInvoice invoice = settlementHelper.findInvoiceOrThrow(request.getInvoiceId());
        invoice.recordPaymentAmount(request.getAmount());

        Payment payment = settlementHelper.buildPayment(
                invoice,
                request.getAmount(),
                request.getPaymentMode(),
                request.getTransactionReference(),
                request.getRemarks()
        );
        paymentRepository.save(payment);
        invoice.getPayments().add(payment);

        return toInvoiceResponse(rentInvoiceRepository.save(invoice));
    }

    @Override
    @Transactional
    public PaymentResponse markInvoiceCashPaid(String staffEmail, Long invoiceId) {
        RentInvoice invoice = settlementHelper.findInvoiceOrThrow(invoiceId);
        return settlementHelper.completeFullRemainingPayment(
                invoice,
                PaymentMode.CASH,
                "CASH-COUNTER",
                "Cash collected by " + staffEmail
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentInvoiceResponse> getInvoicesByMonth(String billingMonth) {
        return fetchInvoicesForMonth(billingMonth).stream()
                .map(this::toInvoiceResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentInvoiceResponse> getMyInvoices(String email) {
        return rentInvoiceRepository.findByAllocationTenantUserEmailOrderByBillingMonthDesc(email).stream()
                .map(this::toInvoiceResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialSummaryResponse getFinancialSummary(String billingMonth) {
        List<RentInvoice> invoices = fetchInvoicesForMonth(billingMonth);
        BigDecimal billed = sumAmounts(invoices, RentInvoice::getTotalAmount);
        BigDecimal collected = sumAmounts(invoices, RentInvoice::getAmountPaid);
        long paidCount = invoices.stream().filter(i -> i.getStatus() == InvoiceStatus.PAID).count();

        long totalBeds = bedRepository.count();
        long occupiedBeds = bedRepository.countByStatus(BedStatus.OCCUPIED);

        return FinancialSummaryResponse.builder()
                .billingMonth(billingMonth != null ? billingMonth : "ALL")
                .totalInvoices(invoices.size())
                .paidInvoices(paidCount)
                .pendingOrPartialInvoices(invoices.size() - paidCount)
                .totalBilledAmount(billed)
                .totalCollectedAmount(collected)
                .totalPendingAmount(billed.subtract(collected))
                .totalBeds(totalBeds)
                .occupiedBeds(occupiedBeds)
                .occupancyPercentage(calculateOccupancyPercentage(totalBeds, occupiedBeds))
                .build();
    }

    private List<BedAllocation> findActiveAllocationsOrThrow() {
        List<BedAllocation> activeAllocations = bedAllocationRepository.findByStatus(AllocationStatus.ACTIVE);
        if (activeAllocations.isEmpty()) {
            throw new BadRequestException("No active bed allocations found to generate invoices");
        }
        return activeAllocations;
    }

    private boolean isAlreadyBilled(Long allocationId, String billingMonth) {
        return rentInvoiceRepository.existsByAllocationIdAndBillingMonth(allocationId, billingMonth);
    }

    private List<RentInvoice> fetchInvoicesForMonth(String billingMonth) {
        return (billingMonth != null && !billingMonth.isBlank())
                ? rentInvoiceRepository.findByBillingMonthOrderByCreatedAtDesc(billingMonth)
                : rentInvoiceRepository.findAll();
    }

    private RentInvoice buildInvoice(BedAllocation alloc, GenerateInvoicesRequest request, int sequence) {
        BigDecimal totalAmount = chargeStrategies.stream()
                .map(strategy -> strategy.calculateCharge(alloc, request))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal electricity = request.getDefaultElectricityCharges() != null
                ? request.getDefaultElectricityCharges()
                : BigDecimal.ZERO;

        String invoiceNumber = String.format("INV-%s-%04d", request.getBillingMonth().replace("-", ""), sequence);

        return RentInvoice.builder()
                .invoiceNumber(invoiceNumber)
                .allocation(alloc)
                .billingMonth(request.getBillingMonth())
                .baseRent(alloc.getAgreedMonthlyRent())
                .electricityCharges(electricity)
                .lateFee(BigDecimal.ZERO)
                .totalAmount(totalAmount)
                .amountPaid(BigDecimal.ZERO)
                .dueDate(request.getDueDate())
                .status(InvoiceStatus.PENDING)
                .build();
    }

    private BigDecimal sumAmounts(List<RentInvoice> invoices, java.util.function.Function<RentInvoice, BigDecimal> extractor) {
        return invoices.stream().map(extractor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private double calculateOccupancyPercentage(long totalBeds, long occupiedBeds) {
        return totalBeds == 0 ? 0.0 : Math.round((occupiedBeds * 10000.0 / totalBeds)) / 100.0;
    }

    private void dispatchBillGeneratedNotificationSafely(RentInvoice invoice) {
        try {
            User tenantUser = invoice.getAllocation().getTenant().getUser();
            InAppNotification notification = InAppNotification.builder()
                    .recipient(tenantUser)
                    .relatedInvoiceId(invoice.getId())
                    .type(NotificationType.BILL_GENERATED)
                    .title("Rent Bill Generated — " + invoice.getBillingMonth())
                    .message("Your rent bill of ₹" + invoice.getTotalAmount()
                            + " (" + invoice.getInvoiceNumber() + ") is ready. Due date: "
                            + invoice.getDueDate() + ". Receipt will be sent after full payment.")
                    .actionUrl("/billing")
                    .build();
            inAppNotificationRepository.save(notification);
        } catch (Exception ex) {
            log.warn("Failed to create BILL_GENERATED notification for invoice {}: {}",
                    invoice.getInvoiceNumber(), ex.getMessage());
        }
    }

    private RentInvoiceResponse toInvoiceResponse(RentInvoice inv) {
        BedAllocation alloc = inv.getAllocation();
        TenantProfile tenant = alloc.getTenant();
        Bed bed = alloc.getBed();
        Room room = bed.getRoom();
        Property prop = room.getProperty();

        return RentInvoiceResponse.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .billingMonth(inv.getBillingMonth())
                .tenantId(tenant.getId())
                .tenantName(tenant.getUser().getFullName())
                .propertyName(prop.getName())
                .roomNumber(room.getRoomNumber())
                .bedCode(bed.getBedCode())
                .baseRent(inv.getBaseRent())
                .electricityCharges(inv.getElectricityCharges())
                .lateFee(inv.getLateFee())
                .totalAmount(inv.getTotalAmount())
                .amountPaid(inv.getAmountPaid())
                .balanceDue(inv.getRemainingBalance())
                .dueDate(inv.getDueDate())
                .status(inv.getStatus())
                .reminderCount(inv.getReminderCount())
                .lastReminderSentAt(inv.getLastReminderSentAt())
                .payments(inv.getPayments().stream().map(settlementHelper::toPaymentResponse).toList())
                .build();
    }
}
