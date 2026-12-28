package com.pgmanagement.smartpg.scheduler;

import com.pgmanagement.smartpg.dto.billing.GenerateInvoicesRequest;
import com.pgmanagement.smartpg.dto.billing.RentInvoiceResponse;
import com.pgmanagement.smartpg.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class MonthlyInvoiceScheduler {

    private final BillingService billingService;
    private final Clock smartPgClock;

    @Value("${smartpg.billing.default-due-day:5}")
    private int defaultDueDay;

    @Value("${smartpg.billing.default-electricity-charges:0}")
    private BigDecimal defaultElectricityCharges;

    @Scheduled(cron = "0 5 0 1 * *", zone = "Asia/Kolkata")
    public void generateCurrentMonthInvoices() {
        generateForMonth(YearMonth.now(smartPgClock));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void catchUpMissingCurrentMonthInvoices() {
        generateForMonth(YearMonth.now(smartPgClock));
    }

    public int generateForMonth(YearMonth month) {
        try {
            int dueDay = Math.max(1, Math.min(defaultDueDay, month.lengthOfMonth()));
            GenerateInvoicesRequest request = new GenerateInvoicesRequest();
            request.setBillingMonth(month.toString());
            request.setDueDate(month.atDay(dueDay));
            request.setDefaultElectricityCharges(
                    defaultElectricityCharges != null ? defaultElectricityCharges : BigDecimal.ZERO
            );

            List<RentInvoiceResponse> generated = billingService.generateMonthlyInvoices(request);
            log.info("Monthly invoice run for {} completed: generated={}", month, generated.size());
            return generated.size();
        } catch (Exception ex) {
            log.warn("Monthly invoice run for {} skipped or encountered an error: {}", month, ex.getMessage());
            return 0;
        }
    }
}
