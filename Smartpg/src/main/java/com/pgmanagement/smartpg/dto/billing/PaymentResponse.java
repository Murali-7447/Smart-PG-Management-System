package com.pgmanagement.smartpg.dto.billing;

import com.pgmanagement.smartpg.entity.PaymentMode;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class PaymentResponse {
    private Long id;
    private String receiptNumber;
    private BigDecimal amount;
    private PaymentMode paymentMode;
    private String transactionReference;
    private String remarks;
    private LocalDateTime paidAt;
    private String receiptDeliveryStatus;
    private String whatsappShareUrl;
}
