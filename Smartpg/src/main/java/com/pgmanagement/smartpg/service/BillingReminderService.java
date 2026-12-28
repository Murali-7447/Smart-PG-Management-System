package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.billing.ReminderRunSummaryResponse;
import com.pgmanagement.smartpg.dto.notification.MyNotificationsResponse;
import com.pgmanagement.smartpg.dto.notification.NotificationResponse;

public interface BillingReminderService {
    ReminderRunSummaryResponse runDueReminders(boolean forceManualRun);
    NotificationResponse sendSingleInvoiceReminder(Long invoiceId);
    MyNotificationsResponse getMyNotifications(String userEmail);
    NotificationResponse markNotificationRead(String userEmail, Long notificationId);
    void markAllNotificationsRead(String userEmail);
}
