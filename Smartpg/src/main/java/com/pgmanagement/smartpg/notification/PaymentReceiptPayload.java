package com.pgmanagement.smartpg.notification;

import com.pgmanagement.smartpg.entity.PaymentMode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable value object containing all details required to render and deliver a payment receipt.
 */
public record PaymentReceiptPayload(
        String tenantName,
        String tenantPhone,
        String propertyName,
        String roomNumber,
        String bedCode,
        String billingMonth,
        BigDecimal amountPaid,
        PaymentMode paymentMode,
        String receiptNumber,
        LocalDateTime paidAt
) {
}
