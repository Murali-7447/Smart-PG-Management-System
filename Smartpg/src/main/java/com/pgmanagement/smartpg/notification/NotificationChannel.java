package com.pgmanagement.smartpg.notification;

/**
 * Strategy interface for dispatching payment receipt notifications across delivery channels.
 */
public interface NotificationChannel {

    NotificationResult sendPaymentReceipt(PaymentReceiptPayload payload);
}
