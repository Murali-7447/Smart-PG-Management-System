import { httpClient } from '../lib/httpClient';
import type {
  ApiResponse,
  FinancialSummaryResponse,
  GenerateInvoicesRequest,
  NotificationResponse,
  PaymentResponse,
  RazorpayOrderResponse,
  RazorpayVerifyRequest,
  RecordPaymentRequest,
  ReminderRunSummaryResponse,
  RentInvoiceResponse,
} from '../types/api';

export const billingService = {
  async generateMonthlyInvoices(
    payload: GenerateInvoicesRequest
  ): Promise<RentInvoiceResponse[]> {
    const response = await httpClient.post<ApiResponse<RentInvoiceResponse[]>>(
      '/billing/invoices/generate',
      payload
    );
    return response.data.data;
  },

  async getInvoicesByMonth(
    billingMonth: string
  ): Promise<RentInvoiceResponse[]> {
    const response = await httpClient.get<ApiResponse<RentInvoiceResponse[]>>(
      '/billing/invoices',
      { params: { billingMonth } }
    );
    return response.data.data;
  },

  async getMyInvoices(): Promise<RentInvoiceResponse[]> {
    const response = await httpClient.get<ApiResponse<RentInvoiceResponse[]>>(
      '/billing/invoices/my'
    );
    return response.data.data;
  },

  async recordPayment(
    payload: RecordPaymentRequest
  ): Promise<PaymentResponse> {
    const response = await httpClient.post<ApiResponse<PaymentResponse>>(
      '/billing/payments',
      payload
    );
    return response.data.data;
  },

  async markInvoiceCashPaid(invoiceId: number): Promise<PaymentResponse> {
    const response = await httpClient.post<ApiResponse<PaymentResponse>>(
      `/billing/invoices/${invoiceId}/mark-cash-paid`
    );
    return response.data.data;
  },

  async createRazorpayOrder(invoiceId: number): Promise<RazorpayOrderResponse> {
    const response = await httpClient.post<ApiResponse<RazorpayOrderResponse>>(
      `/billing/razorpay/create-order/${invoiceId}`
    );
    return response.data.data;
  },

  async verifyRazorpayPayment(
    payload: RazorpayVerifyRequest
  ): Promise<PaymentResponse> {
    const response = await httpClient.post<ApiResponse<PaymentResponse>>(
      '/billing/razorpay/verify',
      payload
    );
    return response.data.data;
  },

  async getFinancialSummary(
    billingMonth: string
  ): Promise<FinancialSummaryResponse> {
    const response = await httpClient.get<
      ApiResponse<FinancialSummaryResponse>
    >('/billing/summary', { params: { billingMonth } });
    return response.data.data;
  },

  async runDueReminders(): Promise<ReminderRunSummaryResponse> {
    const response = await httpClient.post<
      ApiResponse<ReminderRunSummaryResponse>
    >('/billing/reminders/run');
    return response.data.data;
  },

  async sendSingleInvoiceReminder(
    invoiceId: number
  ): Promise<NotificationResponse> {
    const response = await httpClient.post<ApiResponse<NotificationResponse>>(
      `/billing/invoices/${invoiceId}/remind`
    );
    return response.data.data;
  },
};
