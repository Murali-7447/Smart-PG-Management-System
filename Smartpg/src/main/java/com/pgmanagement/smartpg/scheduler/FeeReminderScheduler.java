package com.pgmanagement.smartpg.scheduler;

import com.pgmanagement.smartpg.service.BillingReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class FeeReminderScheduler {

    private final BillingReminderService billingReminderService;

    @Scheduled(cron = "${smartpg.reminders.cron:0 0 9 * * *}", zone = "Asia/Kolkata")
    public void executeDailyFeeReminders() {
        var summary = billingReminderService.runDueReminders(false);
        log.info("Daily fee reminder sweep completed: scanned={}, overdue={}, sent={}, escalations={}, skipped={}",
                summary.getInvoicesScanned(),
                summary.getMarkedOverdueCount(),
                summary.getRemindersSentCount(),
                summary.getEscalationsSentCount(),
                summary.getSkippedAlreadyRemindedCount());
    }
}
