package com.pgmanagement.smartpg.dto.billing;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class FinancialSummaryResponse {
    private String billingMonth;
    private long totalInvoices;
    private long paidInvoices;
    private long pendingOrPartialInvoices;
    private BigDecimal totalBilledAmount;
    private BigDecimal totalCollectedAmount;
    private BigDecimal totalPendingAmount;
    private long totalBeds;
    private long occupiedBeds;
    private double occupancyPercentage;
}
