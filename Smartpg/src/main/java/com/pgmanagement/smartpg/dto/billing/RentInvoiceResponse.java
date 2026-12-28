package com.pgmanagement.smartpg.dto.billing;

import com.pgmanagement.smartpg.entity.InvoiceStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class RentInvoiceResponse {
    private Long id;
    private String invoiceNumber;
    private String billingMonth;
    private Long tenantId;
    private String tenantName;
    private String propertyName;
    private String roomNumber;
    private String bedCode;
    private BigDecimal baseRent;
    private BigDecimal electricityCharges;
    private BigDecimal lateFee;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal balanceDue;
    private LocalDate dueDate;
    private InvoiceStatus status;
    private int reminderCount;
    private LocalDateTime lastReminderSentAt;
    private List<PaymentResponse> payments;
}
