package com.pgmanagement.smartpg.dto.billing;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RazorpayOrderResponse {
    private String orderId;
    private Long amountInPaise;
    private String currency;
    private String razorpayKeyId;
    private Long invoiceId;
    private String invoiceNumber;
    private String billingMonth;
    private String tenantName;
    private String tenantEmail;
    private String tenantPhone;
}
