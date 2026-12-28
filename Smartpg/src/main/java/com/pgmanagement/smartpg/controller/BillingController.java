package com.pgmanagement.smartpg.controller;

import com.pgmanagement.smartpg.dto.ApiResponse;
import com.pgmanagement.smartpg.dto.billing.*;
import com.pgmanagement.smartpg.dto.notification.NotificationResponse;
import com.pgmanagement.smartpg.service.BillingReminderService;
import com.pgmanagement.smartpg.service.BillingService;
import com.pgmanagement.smartpg.service.RazorpayPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;
    private final BillingReminderService billingReminderService;
    private final RazorpayPaymentService razorpayPaymentService;

    @PostMapping("/invoices/generate")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<RentInvoiceResponse>>> generateInvoices(
            @Valid @RequestBody GenerateInvoicesRequest request
    ) {
        List<RentInvoiceResponse> generated = billingService.generateMonthlyInvoices(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Generated " + generated.size() + " rent invoice(s)", generated));
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<List<RentInvoiceResponse>>> getInvoices(
            @RequestParam(required = false) String billingMonth
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Invoices fetched", billingService.getInvoicesByMonth(billingMonth)));
    }

    @GetMapping("/invoices/my")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<RentInvoiceResponse>>> getMyInvoices(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok("Tenant invoices fetched",
                billingService.getMyInvoices(authentication.getName())));
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<RentInvoiceResponse>> recordPayment(
            @Valid @RequestBody RecordPaymentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment recorded successfully", billingService.recordPayment(request)));
    }

    @PostMapping("/invoices/{invoiceId}/mark-cash-paid")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<PaymentResponse>> markInvoiceCashPaid(
            Authentication authentication,
            @PathVariable Long invoiceId
    ) {
        PaymentResponse response = billingService.markInvoiceCashPaid(authentication.getName(), invoiceId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Invoice marked as cash paid", response));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<FinancialSummaryResponse>> getSummary(
            @RequestParam(required = false) String billingMonth
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Financial summary fetched",
                billingService.getFinancialSummary(billingMonth)));
    }

    @PostMapping("/reminders/run")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<ReminderRunSummaryResponse>> runDueReminders() {
        ReminderRunSummaryResponse summary = billingReminderService.runDueReminders(true);
        return ResponseEntity.ok(ApiResponse.ok("Due reminder sweep completed", summary));
    }

    @PostMapping("/invoices/{invoiceId}/remind")
    @PreAuthorize("hasAnyRole('ADMIN', 'WARDEN')")
    public ResponseEntity<ApiResponse<NotificationResponse>> remindInvoice(@PathVariable Long invoiceId) {
        NotificationResponse notification = billingReminderService.sendSingleInvoiceReminder(invoiceId);
        return ResponseEntity.ok(ApiResponse.ok("Payment reminder sent", notification));
    }

    @PostMapping("/razorpay/create-order/{invoiceId}")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<RazorpayOrderResponse>> createRazorpayOrder(
            Authentication authentication,
            @PathVariable Long invoiceId
    ) {
        RazorpayOrderResponse orderResponse = razorpayPaymentService.createOrderForInvoice(
                authentication.getName(),
                invoiceId
        );
        return ResponseEntity.ok(ApiResponse.ok("Razorpay order created", orderResponse));
    }

    @PostMapping("/razorpay/verify")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyRazorpayPayment(
            Authentication authentication,
            @Valid @RequestBody RazorpayVerifyRequest request
    ) {
        PaymentResponse paymentResponse = razorpayPaymentService.verifyAndCompletePayment(
                authentication.getName(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Razorpay payment verified and completed", paymentResponse));
    }
}
