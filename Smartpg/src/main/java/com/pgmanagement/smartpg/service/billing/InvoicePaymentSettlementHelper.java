package com.pgmanagement.smartpg.service.billing;

import com.pgmanagement.smartpg.dto.billing.PaymentResponse;
import com.pgmanagement.smartpg.entity.*;
import com.pgmanagement.smartpg.entity.enums.NotificationType;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.notification.NotificationChannel;
import com.pgmanagement.smartpg.notification.NotificationResult;
import com.pgmanagement.smartpg.notification.PaymentReceiptPayload;
import com.pgmanagement.smartpg.repository.InAppNotificationRepository;
import com.pgmanagement.smartpg.repository.PaymentRepository;
import com.pgmanagement.smartpg.repository.RentInvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Shared billing settlement helper for completing full invoice payments
 * and dispatching payment receipts without duplicating settlement logic.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InvoicePaymentSettlementHelper {

    private final RentInvoiceRepository rentInvoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InAppNotificationRepository inAppNotificationRepository;
    private final NotificationChannel notificationChannel;

    public RentInvoice findInvoiceOrThrow(Long invoiceId) {
        return rentInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
    }

    public void verifyInvoiceOwnership(RentInvoice invoice, String tenantEmail) {
        String ownerEmail = invoice.getAllocation().getTenant().getUser().getEmail();
        if (!ownerEmail.equalsIgnoreCase(tenantEmail)) {
            throw new BadRequestException("You are not authorized to pay this invoice");
        }
    }

    public BigDecimal ensurePayableBalance(RentInvoice invoice) {
        BigDecimal remainingBalance = invoice.getRemainingBalance();
        if (invoice.getStatus() == InvoiceStatus.PAID || remainingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Invoice is already fully paid");
        }
        return remainingBalance;
    }

    @Transactional
    public PaymentResponse completeFullRemainingPayment(
            RentInvoice invoice,
            PaymentMode mode,
            String reference,
            String remarks
    ) {
        BigDecimal remainingBalance = ensurePayableBalance(invoice);
        invoice.recordPaymentAmount(remainingBalance);

        Payment payment = buildPayment(invoice, remainingBalance, mode, reference, remarks);
        Payment savedPayment = paymentRepository.save(payment);
        invoice.getPayments().add(savedPayment);
        rentInvoiceRepository.save(invoice);

        NotificationResult notificationResult = dispatchReceiptSafely(invoice, savedPayment);
        savePaymentReceiptNotificationSafely(invoice, savedPayment, notificationResult);
        return toPaymentResponse(savedPayment, notificationResult);
    }

    public Payment buildPayment(
            RentInvoice invoice,
            BigDecimal amount,
            PaymentMode mode,
            String transactionReference,
            String remarks
    ) {
        String receiptNumber = "RCPT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return Payment.builder()
                .receiptNumber(receiptNumber)
                .invoice(invoice)
                .amount(amount)
                .paymentMode(mode)
                .transactionReference(transactionReference)
                .remarks(remarks)
                .build();
    }

    public PaymentResponse toPaymentResponse(Payment payment) {
        return toPaymentResponse(payment, null);
    }

    public PaymentResponse toPaymentResponse(Payment payment, NotificationResult notificationResult) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .receiptNumber(payment.getReceiptNumber())
                .amount(payment.getAmount())
                .paymentMode(payment.getPaymentMode())
                .transactionReference(payment.getTransactionReference())
                .remarks(payment.getRemarks())
                .paidAt(payment.getPaidAt())
                .receiptDeliveryStatus(notificationResult != null ? notificationResult.deliveryStatus().name() : null)
                .whatsappShareUrl(notificationResult != null ? notificationResult.whatsappShareUrl() : null)
                .build();
    }

    private NotificationResult dispatchReceiptSafely(RentInvoice invoice, Payment payment) {
        try {
            BedAllocation allocation = invoice.getAllocation();
            User tenantUser = allocation.getTenant().getUser();
            Bed bed = allocation.getBed();
            Room room = bed.getRoom();
            Property property = room.getProperty();

            PaymentReceiptPayload payload = new PaymentReceiptPayload(
                    tenantUser.getFullName(),
                    tenantUser.getPhone(),
                    property.getName(),
                    room.getRoomNumber(),
                    bed.getBedCode(),
                    invoice.getBillingMonth(),
                    payment.getAmount(),
                    payment.getPaymentMode(),
                    payment.getReceiptNumber(),
                    payment.getPaidAt()
            );
            return notificationChannel.sendPaymentReceipt(payload);
        } catch (Exception ex) {
            log.warn("Receipt notification failed for payment {}: {}", payment.getReceiptNumber(), ex.getMessage());
            return NotificationResult.failed(null, "Notification dispatch failed");
        }
    }

    private void savePaymentReceiptNotificationSafely(
            RentInvoice invoice,
            Payment payment,
            NotificationResult notificationResult
    ) {
        try {
            User tenantUser = invoice.getAllocation().getTenant().getUser();
            String whatsappUrl = notificationResult != null ? notificationResult.whatsappShareUrl() : null;
            InAppNotification notification = InAppNotification.builder()
                    .recipient(tenantUser)
                    .relatedInvoiceId(invoice.getId())
                    .type(NotificationType.PAYMENT_RECEIPT)
                    .title("Payment Receipt — " + payment.getReceiptNumber())
                    .message("Payment of ₹" + payment.getAmount() + " via " + payment.getPaymentMode()
                            + " confirmed for " + invoice.getBillingMonth()
                            + ". Receipt: " + payment.getReceiptNumber())
                    .actionUrl("/billing")
                    .whatsappShareUrl(whatsappUrl)
                    .build();
            inAppNotificationRepository.save(notification);
        } catch (Exception ex) {
            log.warn("Failed to save PAYMENT_RECEIPT in-app notification for {}: {}",
                    payment.getReceiptNumber(), ex.getMessage());
        }
    }
}
