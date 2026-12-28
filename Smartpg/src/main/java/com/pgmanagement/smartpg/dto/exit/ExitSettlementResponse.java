package com.pgmanagement.smartpg.dto.exit;

import com.pgmanagement.smartpg.entity.enums.RefundStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class ExitSettlementResponse {
    private Long id;
    private Long allocationId;
    private String tenantName;
    private String propertyName;
    private String roomNumber;
    private String bedCode;
    private LocalDate noticeDate;
    private LocalDate actualCheckOutDate;
    private long noticeDaysServed;
    private BigDecimal securityDepositPaid;
    private BigDecimal unpaidInvoiceDues;
    private BigDecimal shortNoticePenalty;
    private BigDecimal damageDeductions;
    private BigDecimal netRefundAmount;
    private BigDecimal additionalAmountPayable;
    private String deductionNotes;
    private LocalDate settlementDate;
    private String settledBy;
    private RefundStatus refundStatus;
    private String refundTransactionReference;
    private LocalDateTime refundedAt;
}
