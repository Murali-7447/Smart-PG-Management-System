package com.pgmanagement.smartpg.notification;

/**
 * Outcome of a notification dispatch attempt.
 */
public record NotificationResult(
        DeliveryStatus deliveryStatus,
        String whatsappShareUrl,
        String message
) {
    public enum DeliveryStatus {
        SENT,
        SIMULATED,
        FAILED
    }

    public static NotificationResult simulated(String whatsappShareUrl, String message) {
        return new NotificationResult(DeliveryStatus.SIMULATED, whatsappShareUrl, message);
    }

    public static NotificationResult sent(String whatsappShareUrl, String message) {
        return new NotificationResult(DeliveryStatus.SENT, whatsappShareUrl, message);
    }

    public static NotificationResult failed(String whatsappShareUrl, String message) {
        return new NotificationResult(DeliveryStatus.FAILED, whatsappShareUrl, message);
    }
}
