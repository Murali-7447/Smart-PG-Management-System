package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.billing.FinancialSummaryResponse;
import com.pgmanagement.smartpg.dto.billing.GenerateInvoicesRequest;
import com.pgmanagement.smartpg.dto.billing.PaymentResponse;
import com.pgmanagement.smartpg.dto.billing.RecordPaymentRequest;
import com.pgmanagement.smartpg.dto.billing.RentInvoiceResponse;

import java.util.List;

public interface BillingService {
    List<RentInvoiceResponse> generateMonthlyInvoices(GenerateInvoicesRequest request);
    RentInvoiceResponse recordPayment(RecordPaymentRequest request);
    PaymentResponse markInvoiceCashPaid(String staffEmail, Long invoiceId);
    List<RentInvoiceResponse> getInvoicesByMonth(String billingMonth);
    List<RentInvoiceResponse> getMyInvoices(String email);
    FinancialSummaryResponse getFinancialSummary(String billingMonth);
}
