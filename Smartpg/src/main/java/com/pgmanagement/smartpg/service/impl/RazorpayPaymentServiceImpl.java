package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.billing.PaymentResponse;
import com.pgmanagement.smartpg.dto.billing.RazorpayOrderResponse;
import com.pgmanagement.smartpg.dto.billing.RazorpayVerifyRequest;
import com.pgmanagement.smartpg.entity.BedAllocation;
import com.pgmanagement.smartpg.entity.PaymentMode;
import com.pgmanagement.smartpg.entity.RentInvoice;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.repository.RentInvoiceRepository;
import com.pgmanagement.smartpg.service.RazorpayPaymentService;
import com.pgmanagement.smartpg.service.billing.InvoicePaymentSettlementHelper;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Razorpay Standard Checkout integration for tenant invoice payments.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RazorpayPaymentServiceImpl implements RazorpayPaymentService {

    private static final String CURRENCY_INR = "INR";
    private static final BigDecimal PAISE_MULTIPLIER = BigDecimal.valueOf(100);

    private final RentInvoiceRepository rentInvoiceRepository;
    private final InvoicePaymentSettlementHelper settlementHelper;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    @Override
    @Transactional
    public RazorpayOrderResponse createOrderForInvoice(String tenantEmail, Long invoiceId) {
        RentInvoice invoice = settlementHelper.findInvoiceOrThrow(invoiceId);
        settlementHelper.verifyInvoiceOwnership(invoice, tenantEmail);
        BigDecimal remainingBalance = settlementHelper.ensurePayableBalance(invoice);

        long amountInPaise = remainingBalance.multiply(PAISE_MULTIPLIER).longValueExact();
        String orderId = createGatewayOrder(amountInPaise, invoice.getInvoiceNumber());

        invoice.setRazorpayOrderId(orderId);
        rentInvoiceRepository.save(invoice);

        BedAllocation allocation = invoice.getAllocation();
        User tenantUser = allocation.getTenant().getUser();

        return RazorpayOrderResponse.builder()
                .orderId(orderId)
                .amountInPaise(amountInPaise)
                .currency(CURRENCY_INR)
                .razorpayKeyId(razorpayKeyId)
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .billingMonth(invoice.getBillingMonth())
                .tenantName(tenantUser.getFullName())
                .tenantEmail(tenantUser.getEmail())
                .tenantPhone(tenantUser.getPhone())
                .build();
    }

    @Override
    @Transactional
    public PaymentResponse verifyAndCompletePayment(String tenantEmail, RazorpayVerifyRequest request) {
        RentInvoice invoice = settlementHelper.findInvoiceOrThrow(request.getInvoiceId());
        settlementHelper.verifyInvoiceOwnership(invoice, tenantEmail);
        settlementHelper.ensurePayableBalance(invoice);

        verifyOrderIdMatches(invoice, request.getRazorpayOrderId());
        verifyPaymentSignature(request);

        return settlementHelper.completeFullRemainingPayment(
                invoice,
                PaymentMode.UPI,
                request.getRazorpayPaymentId(),
                "Razorpay Checkout payment"
        );
    }

    private String createGatewayOrder(long amountInPaise, String invoiceNumber) {
        try {
            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", CURRENCY_INR);
            orderRequest.put("receipt", invoiceNumber);

            Order order = client.orders.create(orderRequest);
            return order.get("id");
        } catch (RazorpayException ex) {
            log.error("Failed to create Razorpay order for invoice {}: {}", invoiceNumber, ex.getMessage());
            throw new BadRequestException("Unable to initiate Razorpay payment order: " + ex.getMessage());
        }
    }

    private void verifyOrderIdMatches(RentInvoice invoice, String requestOrderId) {
        String expectedOrderId = invoice.getRazorpayOrderId();
        if (expectedOrderId == null || !expectedOrderId.equals(requestOrderId)) {
            throw new BadRequestException("Razorpay order ID does not match this invoice");
        }
    }

    private void verifyPaymentSignature(RazorpayVerifyRequest request) {
        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", request.getRazorpayOrderId());
            options.put("razorpay_payment_id", request.getRazorpayPaymentId());
            options.put("razorpay_signature", request.getRazorpaySignature());

            boolean isValid = Utils.verifyPaymentSignature(options, razorpayKeySecret);
            if (!isValid) {
                throw new BadRequestException("Invalid Razorpay payment signature");
            }
        } catch (RazorpayException ex) {
            log.warn("Razorpay signature verification error for order {}: {}", request.getRazorpayOrderId(), ex.getMessage());
            throw new BadRequestException("Invalid Razorpay payment signature");
        }
    }
}
