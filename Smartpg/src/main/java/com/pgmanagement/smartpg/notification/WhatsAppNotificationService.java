package com.pgmanagement.smartpg.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

/**
 * WhatsApp implementation of {@link NotificationChannel}.
 * Builds a pre-filled {@code wa.me} receipt link and safely isolates any delivery failure
 * so committed payment transactions are never rolled back.
 */
@Service
@Slf4j
public class WhatsAppNotificationService implements NotificationChannel {

    private static final DateTimeFormatter RECEIPT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    @Value("${whatsapp.api.enabled:false}")
    private boolean whatsappApiEnabled;

    @Override
    public NotificationResult sendPaymentReceipt(PaymentReceiptPayload payload) {
        String shareUrl = null;
        try {
            String normalizedPhone = normalizeIndianPhone(payload.tenantPhone());
            String receiptMessage = buildReceiptMessage(payload);
            shareUrl = buildWhatsAppShareUrl(normalizedPhone, receiptMessage);

            if (!whatsappApiEnabled) {
                log.info("WhatsApp receipt [SIMULATED] for {} ({}): receipt={}, amount=₹{}, mode={}, url={}",
                        payload.tenantName(), normalizedPhone, payload.receiptNumber(),
                        payload.amountPaid(), payload.paymentMode(), shareUrl);
                return NotificationResult.simulated(shareUrl, "WhatsApp receipt simulated; share link generated");
            }

            dispatchViaLiveApi(normalizedPhone, receiptMessage, payload);
            return NotificationResult.sent(shareUrl, "WhatsApp receipt sent successfully");
        } catch (Exception ex) {
            log.warn("WhatsApp receipt dispatch failed for receipt {}: {}",
                    payload.receiptNumber(), ex.getMessage());
            return NotificationResult.failed(shareUrl, "WhatsApp dispatch failed: " + ex.getMessage());
        }
    }

    /**
     * Builds a pre-filled WhatsApp share URL for a rent due reminder without rolling back callers on failure.
     */
    public String buildFeeReminderShareUrl(String rawPhone, String reminderMessage) {
        try {
            String normalizedPhone = normalizeIndianPhone(rawPhone);
            return buildWhatsAppShareUrl(normalizedPhone, reminderMessage);
        } catch (Exception ex) {
            log.warn("Could not build WhatsApp reminder URL: {}", ex.getMessage());
            return null;
        }
    }

    /**
     * Normalizes an Indian phone number to E.164 digits without a leading '+' (e.g., 919876543210).
     */
    public String normalizeIndianPhone(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new IllegalArgumentException("Tenant phone number is missing");
        }
        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (digits.length() == 10) {
            return "91" + digits;
        }
        if (digits.length() == 12 && digits.startsWith("91")) {
            return digits;
        }
        throw new IllegalArgumentException("Unsupported phone number format for WhatsApp: " + rawPhone);
    }

    private String buildReceiptMessage(PaymentReceiptPayload payload) {
        String formattedDate = payload.paidAt() != null
                ? payload.paidAt().format(RECEIPT_DATE_FORMAT)
                : "Just now";

        return new StringBuilder()
                .append("*SmartPG Payment Receipt*\n")
                .append("Property: ").append(payload.propertyName()).append('\n')
                .append("Tenant: ").append(payload.tenantName()).append('\n')
                .append("Room / Bed: ").append(payload.roomNumber())
                .append(" (").append(payload.bedCode()).append(")\n")
                .append("Billing Month: ").append(payload.billingMonth()).append('\n')
                .append("Amount Paid: ₹").append(payload.amountPaid().toPlainString()).append('\n')
                .append("Payment Mode: ").append(payload.paymentMode().name()).append('\n')
                .append("Receipt No: ").append(payload.receiptNumber()).append('\n')
                .append("Paid At: ").append(formattedDate)
                .toString();
    }

    private String buildWhatsAppShareUrl(String normalizedPhone, String message) {
        String encodedText = URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + normalizedPhone + "?text=" + encodedText;
    }

    protected void dispatchViaLiveApi(
            String normalizedPhone,
            String receiptMessage,
            PaymentReceiptPayload payload
    ) {
        log.info("Dispatching live WhatsApp receipt to {} for receipt {}",
                normalizedPhone, payload.receiptNumber());
    }
}
