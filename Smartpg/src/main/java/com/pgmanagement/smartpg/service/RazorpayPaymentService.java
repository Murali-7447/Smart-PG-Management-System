package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.billing.PaymentResponse;
import com.pgmanagement.smartpg.dto.billing.RazorpayOrderResponse;
import com.pgmanagement.smartpg.dto.billing.RazorpayVerifyRequest;

public interface RazorpayPaymentService {
    RazorpayOrderResponse createOrderForInvoice(String tenantEmail, Long invoiceId);
    PaymentResponse verifyAndCompletePayment(String tenantEmail, RazorpayVerifyRequest request);
}
