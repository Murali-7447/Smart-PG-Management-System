package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.exit.*;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.BedAllocationRepository;
import com.pgmanagement.smartpg.repository.BedRepository;
import com.pgmanagement.smartpg.repository.ExitSettlementRepository;
import com.pgmanagement.smartpg.repository.RentInvoiceRepository;
import com.pgmanagement.smartpg.service.ExitSettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExitSettlementServiceImpl implements ExitSettlementService {

    private static final int REQUIRED_NOTICE_DAYS = 30;
    private static final BigDecimal SHORT_NOTICE_PENALTY_RATE = new BigDecimal("0.50");

    private final BedAllocationRepository bedAllocationRepository;
    private final RentInvoiceRepository rentInvoiceRepository;
    private final ExitSettlementRepository exitSettlementRepository;
    private final BedRepository bedRepository;

    @Override
    @Transactional
    public UpcomingVacancyResponse initiateNoticePeriod(String tenantEmail, InitiateNoticeRequest request) {
        BedAllocation allocation = findTenantCurrentAllocationOrThrow(tenantEmail);
        String reason = request.getReason() != null ? request.getReason().trim() : null;
        allocation.initiateNoticePeriod(LocalDate.now(), request.getExpectedVacateDate(), reason);
        BedAllocation saved = bedAllocationRepository.save(allocation);
        return toUpcomingVacancyResponse(saved);
    }

    @Override
    @Transactional
    public void withdrawNoticePeriod(String tenantEmail) {
        BedAllocation allocation = findTenantCurrentAllocationOrThrow(tenantEmail);
        allocation.withdrawNoticePeriod();
        bedAllocationRepository.save(allocation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UpcomingVacancyResponse> getUpcomingVacancies() {
        return bedAllocationRepository
                .findByStatusOrderByExpectedVacateDateAsc(AllocationStatus.NOTICE_PERIOD)
                .stream()
                .map(this::toUpcomingVacancyResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ExitSettlementResponse previewExitSettlement(
            Long allocationId,
            LocalDate actualCheckOutDate,
            BigDecimal damageDeductions,
            boolean waiveShortNoticePenalty
    ) {
        BedAllocation allocation = findAllocationOrThrow(allocationId);
        LocalDate effectiveCheckOut = actualCheckOutDate != null ? actualCheckOutDate : LocalDate.now();
        BigDecimal effectiveDamages = damageDeductions != null ? damageDeductions : BigDecimal.ZERO;

        SettlementCalculation calc = calculateSettlement(
                allocation, effectiveCheckOut, effectiveDamages, waiveShortNoticePenalty
        );

        ExitSettlement preview = ExitSettlement.create(
                allocation,
                allocation.getSecurityDepositPaid(),
                calc.unpaidInvoiceDues(),
                calc.shortNoticePenalty(),
                effectiveDamages,
                null,
                LocalDate.now(),
                "PREVIEW"
        );

        return toExitSettlementResponse(preview, effectiveCheckOut, calc.noticeDaysServed());
    }

    @Override
    @Transactional
    public ExitSettlementResponse completeExitSettlement(
            String staffEmail,
            Long allocationId,
            CompleteExitSettlementRequest request
    ) {
        if (exitSettlementRepository.existsByAllocationId(allocationId)) {
            throw new BadRequestException("Exit settlement already completed for this allocation");
        }

        BedAllocation allocation = findAllocationOrThrow(allocationId);
        SettlementCalculation calc = calculateSettlement(
                allocation,
                request.getActualCheckOutDate(),
                request.getDamageDeductions(),
                request.isWaiveShortNoticePenalty()
        );

        settleUnpaidInvoices(allocationId);

        String notes = request.getDeductionNotes() != null ? request.getDeductionNotes().trim() : null;
        ExitSettlement settlement = ExitSettlement.create(
                allocation,
                allocation.getSecurityDepositPaid(),
                calc.unpaidInvoiceDues(),
                calc.shortNoticePenalty(),
                request.getDamageDeductions(),
                notes,
                LocalDate.now(),
                staffEmail
        );

        allocation.completeVacate(request.getActualCheckOutDate());
        bedAllocationRepository.save(allocation);

        Bed bed = allocation.getBed();
        bed.markAvailable();
        if (request.isMarkBedForMaintenance()) {
            bed.updateManualStatus(BedStatus.MAINTENANCE);
        }
        bedRepository.save(bed);

        ExitSettlement saved = exitSettlementRepository.save(settlement);
        return toExitSettlementResponse(saved, allocation.getCheckOutDate(), calc.noticeDaysServed());
    }

    @Override
    @Transactional
    public ExitSettlementResponse markRefundPaid(Long settlementId, MarkRefundPaidRequest request) {
        ExitSettlement settlement = exitSettlementRepository.findById(settlementId)
                .orElseThrow(() -> new ResourceNotFoundException("Exit settlement not found with id: " + settlementId));
        settlement.markRefunded(request.getTransactionReference().trim());
        ExitSettlement saved = exitSettlementRepository.save(settlement);

        BedAllocation allocation = saved.getAllocation();
        LocalDate checkOutDate = allocation.getCheckOutDate() != null ? allocation.getCheckOutDate() : saved.getSettlementDate();
        long noticeDaysServed = computeNoticeDaysServed(allocation.getNoticeDate(), checkOutDate);
        return toExitSettlementResponse(saved, checkOutDate, noticeDaysServed);
    }

    @Override
    @Transactional(readOnly = true)
    public ExitSettlementResponse getMyExitSettlement(String tenantEmail) {
        return exitSettlementRepository
                .findTopByAllocationTenantUserEmailIgnoreCaseOrderByCreatedAtDesc(tenantEmail)
                .map(settlement -> {
                    BedAllocation allocation = settlement.getAllocation();
                    LocalDate checkOutDate = allocation.getCheckOutDate() != null
                            ? allocation.getCheckOutDate()
                            : settlement.getSettlementDate();
                    long noticeDays = computeNoticeDaysServed(allocation.getNoticeDate(), checkOutDate);
                    return toExitSettlementResponse(settlement, checkOutDate, noticeDays);
                })
                .orElse(null);
    }

    private BedAllocation findTenantCurrentAllocationOrThrow(String tenantEmail) {
        return bedAllocationRepository
                .findFirstByTenantUserEmailIgnoreCaseAndStatusIn(
                        tenantEmail, List.of(AllocationStatus.ACTIVE, AllocationStatus.NOTICE_PERIOD)
                )
                .orElseThrow(() -> new ResourceNotFoundException("No active bed allocation found for tenant"));
    }

    private BedAllocation findAllocationOrThrow(Long allocationId) {
        return bedAllocationRepository.findById(allocationId)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + allocationId));
    }

    private SettlementCalculation calculateSettlement(
            BedAllocation allocation,
            LocalDate actualCheckOutDate,
            BigDecimal damageDeductions,
            boolean waiveShortNoticePenalty
    ) {
        if (damageDeductions == null || damageDeductions.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Damage deductions cannot be negative");
        }
        if (actualCheckOutDate.isBefore(allocation.getCheckInDate())) {
            throw new BadRequestException("Actual check-out date cannot be before check-in date");
        }

        List<RentInvoice> unpaidInvoices = rentInvoiceRepository
                .findByAllocationIdAndStatusNot(allocation.getId(), InvoiceStatus.PAID);

        BigDecimal unpaidInvoiceDues = unpaidInvoices.stream()
                .map(RentInvoice::getRemainingBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long noticeDaysServed = computeNoticeDaysServed(allocation.getNoticeDate(), actualCheckOutDate);
        BigDecimal shortNoticePenalty = (!waiveShortNoticePenalty && noticeDaysServed < REQUIRED_NOTICE_DAYS)
                ? allocation.getAgreedMonthlyRent().multiply(SHORT_NOTICE_PENALTY_RATE).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new SettlementCalculation(unpaidInvoiceDues, noticeDaysServed, shortNoticePenalty);
    }

    private long computeNoticeDaysServed(LocalDate noticeDate, LocalDate actualCheckOutDate) {
        if (noticeDate == null || actualCheckOutDate == null) {
            return 0L;
        }
        return Math.max(0L, ChronoUnit.DAYS.between(noticeDate, actualCheckOutDate));
    }

    private void settleUnpaidInvoices(Long allocationId) {
        List<RentInvoice> unpaidInvoices = rentInvoiceRepository
                .findByAllocationIdAndStatusNot(allocationId, InvoiceStatus.PAID);

        for (RentInvoice invoice : unpaidInvoices) {
            BigDecimal remaining = invoice.getRemainingBalance();
            if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                invoice.recordPaymentAmount(remaining);
                rentInvoiceRepository.save(invoice);
            }
        }
    }

    private UpcomingVacancyResponse toUpcomingVacancyResponse(BedAllocation allocation) {
        Bed bed = allocation.getBed();
        Room room = bed.getRoom();
        Property property = room.getProperty();
        TenantProfile tenant = allocation.getTenant();
        long daysRemaining = allocation.getExpectedVacateDate() != null
                ? ChronoUnit.DAYS.between(LocalDate.now(), allocation.getExpectedVacateDate())
                : 0L;

        return UpcomingVacancyResponse.builder()
                .allocationId(allocation.getId())
                .tenantId(tenant.getId())
                .tenantName(tenant.getUser().getFullName())
                .propertyName(property.getName())
                .roomNumber(room.getRoomNumber())
                .bedCode(bed.getBedCode())
                .noticeDate(allocation.getNoticeDate())
                .expectedVacateDate(allocation.getExpectedVacateDate())
                .noticeReason(allocation.getNoticeReason())
                .daysRemaining(daysRemaining)
                .build();
    }

    private ExitSettlementResponse toExitSettlementResponse(
            ExitSettlement settlement,
            LocalDate actualCheckOutDate,
            long noticeDaysServed
    ) {
        BedAllocation allocation = settlement.getAllocation();
        Bed bed = allocation.getBed();
        Room room = bed.getRoom();
        Property property = room.getProperty();
        TenantProfile tenant = allocation.getTenant();

        return ExitSettlementResponse.builder()
                .id(settlement.getId())
                .allocationId(allocation.getId())
                .tenantName(tenant.getUser().getFullName())
                .propertyName(property.getName())
                .roomNumber(room.getRoomNumber())
                .bedCode(bed.getBedCode())
                .noticeDate(allocation.getNoticeDate())
                .actualCheckOutDate(actualCheckOutDate)
                .noticeDaysServed(noticeDaysServed)
                .securityDepositPaid(settlement.getSecurityDepositPaid())
                .unpaidInvoiceDues(settlement.getUnpaidInvoiceDues())
                .shortNoticePenalty(settlement.getShortNoticePenalty())
                .damageDeductions(settlement.getDamageDeductions())
                .netRefundAmount(settlement.getNetRefundAmount())
                .additionalAmountPayable(settlement.getAdditionalAmountPayable())
                .deductionNotes(settlement.getDeductionNotes())
                .settlementDate(settlement.getSettlementDate())
                .settledBy(settlement.getSettledBy())
                .refundStatus(settlement.getRefundStatus())
                .refundTransactionReference(settlement.getRefundTransactionReference())
                .refundedAt(settlement.getRefundedAt())
                .build();
    }

    private record SettlementCalculation(
            BigDecimal unpaidInvoiceDues,
            long noticeDaysServed,
            BigDecimal shortNoticePenalty
    ) {
    }
}
