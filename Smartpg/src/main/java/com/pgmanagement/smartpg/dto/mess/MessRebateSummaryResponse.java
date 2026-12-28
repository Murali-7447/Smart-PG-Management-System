package com.pgmanagement.smartpg.dto.mess;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class MessRebateSummaryResponse {
    private String yearMonth;
    private int minConsecutiveDaysRequired;
    private BigDecimal dailyRebateRate;
    private int fullSkippedDaysCount;
    private int longestConsecutiveStreak;
    private boolean eligible;
    private BigDecimal estimatedRebateAmount;
    private List<LocalDate> qualifyingDates;
}
