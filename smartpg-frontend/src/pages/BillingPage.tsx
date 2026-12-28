import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  Banknote,
  BellRing,
  CheckCircle2,
  CreditCard,
  ExternalLink,
  FilePlus2,
  IndianRupee,
  MessageCircle,
  Receipt,
  X,
} from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { StatCard } from '../components/ui/StatCard';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import {
  formatCurrency,
  formatDate,
  formatDateTime,
  formatEnumLabel,
  getCurrentBillingMonth,
  getTodayIsoDate,
} from '../lib/formatters';
import { billingService } from '../services/billingService';
import type {
  FinancialSummaryResponse,
  PaymentMode,
  RentInvoiceResponse,
} from '../types/api';

export function BillingPage() {
  const { isStaff } = useAuth();
  const { showSuccess, showError } = useToast();

  const [billingMonth, setBillingMonth] = useState(getCurrentBillingMonth());
  const [invoices, setInvoices] = useState<RentInvoiceResponse[]>([]);
  const [summary, setSummary] = useState<FinancialSummaryResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const [isGenerateOpen, setIsGenerateOpen] = useState(false);
  const [payingInvoice, setPayingInvoice] =
    useState<RentInvoiceResponse | null>(null);
  const [inspectingInvoice, setInspectingInvoice] =
    useState<RentInvoiceResponse | null>(null);

  // Generate invoices form
  const [genMonth, setGenMonth] = useState(getCurrentBillingMonth());
  const [dueDate, setDueDate] = useState(getTodayIsoDate());
  const [electricityCharges, setElectricityCharges] = useState(500);
  const [isGenerating, setIsGenerating] = useState(false);

  // Record payment form (full-amount-only staff settlement)
  const [paymentMode, setPaymentMode] = useState<PaymentMode>('UPI');
  const [transactionReference, setTransactionReference] = useState('');
  const [remarks, setRemarks] = useState('');
  const [isRecordingPayment, setIsRecordingPayment] = useState(false);

  // Tenant Razorpay Standard Checkout state
  const [payingRazorpayInvoiceId, setPayingRazorpayInvoiceId] = useState<
    number | null
  >(null);

  // Staff one-click cash settlement modal
  const [cashConfirmInvoice, setCashConfirmInvoice] =
    useState<RentInvoiceResponse | null>(null);
  const [isMarkingCashPaid, setIsMarkingCashPaid] = useState(false);

  // Post-payment WhatsApp receipt banner
  const [lastPaymentReceipt, setLastPaymentReceipt] = useState<{
    receiptNumber: string;
    whatsappShareUrl?: string;
    actionLabel: string;
  } | null>(null);

  // Reminders state
  const [isRunningReminders, setIsRunningReminders] = useState(false);
  const [remindingInvoiceId, setRemindingInvoiceId] = useState<number | null>(
    null
  );
  const [reminderBanner, setReminderBanner] = useState<{
    summaryText: string;
    whatsappShareUrl?: string | null;
  } | null>(null);

  const loadBillingData = useCallback(async () => {
    setIsLoading(true);
    try {
      if (isStaff) {
        const [invoiceList, summaryData] = await Promise.all([
          billingService.getInvoicesByMonth(billingMonth),
          billingService.getFinancialSummary(billingMonth),
        ]);
        setInvoices(invoiceList);
        setSummary(summaryData);
      } else {
        const myInvoices = await billingService.getMyInvoices();
        setInvoices(myInvoices);
      }
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load billing data.'));
    } finally {
      setIsLoading(false);
    }
  }, [isStaff, billingMonth, showError]);

  useEffect(() => {
    loadBillingData();
  }, [loadBillingData]);

  const handleGenerateInvoices = async (event: FormEvent) => {
    event.preventDefault();
    setIsGenerating(true);
    try {
      const generated = await billingService.generateMonthlyInvoices({
        billingMonth: genMonth,
        dueDate,
        defaultElectricityCharges: Number(electricityCharges),
      });
      showSuccess(
        `Generated ${generated.length} invoices for ${genMonth}.`
      );
      setIsGenerateOpen(false);
      setBillingMonth(genMonth);
      window.dispatchEvent(new CustomEvent('smartpg:notifications-refresh'));
      await loadBillingData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to generate invoices.'));
    } finally {
      setIsGenerating(false);
    }
  };

  const openPaymentModal = (invoice: RentInvoiceResponse) => {
    setPayingInvoice(invoice);
    setPaymentMode('UPI');
    setTransactionReference('');
    setRemarks('');
  };

  const handleRecordPayment = async (event: FormEvent) => {
    event.preventDefault();
    if (!payingInvoice || isRecordingPayment) return;

    setIsRecordingPayment(true);
    try {
      const receipt = await billingService.recordPayment({
        invoiceId: payingInvoice.id,
        amount: payingInvoice.balanceDue,
        paymentMode,
        transactionReference: transactionReference.trim() || undefined,
        remarks: remarks.trim() || undefined,
      });
      showSuccess(`Payment recorded. Receipt: ${receipt.receiptNumber}`);
      setPayingInvoice(null);
      window.dispatchEvent(new CustomEvent('smartpg:notifications-refresh'));
      await loadBillingData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to record payment.'));
    } finally {
      setIsRecordingPayment(false);
    }
  };

  const handleRazorpayPay = async (invoice: RentInvoiceResponse) => {
    if (payingRazorpayInvoiceId !== null) return;

    if (!window.Razorpay) {
      showError(
        'Razorpay checkout script failed to load. Please check your connection and refresh.'
      );
      return;
    }

    setPayingRazorpayInvoiceId(invoice.id);
    try {
      const order = await billingService.createRazorpayOrder(invoice.id);

      const rzp = new window.Razorpay({
        key: order.razorpayKeyId,
        amount: order.amountInPaise,
        currency: order.currency,
        name: 'SmartPG',
        description: `Rent Invoice ${order.invoiceNumber} (${order.billingMonth})`,
        order_id: order.orderId,
        prefill: {
          name: order.tenantName,
          email: order.tenantEmail,
          contact: order.tenantPhone,
        },
        theme: { color: '#4f46e5' },
        handler: async (response) => {
          try {
            const receipt = await billingService.verifyRazorpayPayment({
              invoiceId: invoice.id,
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            setLastPaymentReceipt({
              receiptNumber: receipt.receiptNumber,
              whatsappShareUrl: receipt.whatsappShareUrl,
              actionLabel: 'Open WhatsApp Receipt',
            });
            showSuccess(`Payment successful! Receipt: ${receipt.receiptNumber}`);
            window.dispatchEvent(new CustomEvent('smartpg:notifications-refresh'));
            await loadBillingData();
          } catch (verifyError) {
            showError(
              extractApiErrorMessage(
                verifyError,
                'Payment verification failed. Please contact support.'
              )
            );
          } finally {
            setPayingRazorpayInvoiceId(null);
          }
        },
        modal: {
          ondismiss: () => {
            setPayingRazorpayInvoiceId(null);
          },
        },
      });

      rzp.on('payment.failed', (failureResponse) => {
        setPayingRazorpayInvoiceId(null);
        showError(
          failureResponse.error?.description ||
            'Razorpay payment failed. Please try again.'
        );
      });

      rzp.open();
    } catch (error) {
      setPayingRazorpayInvoiceId(null);
      showError(
        extractApiErrorMessage(error, 'Failed to initiate Razorpay checkout.')
      );
    }
  };

  const handleConfirmCashPaid = async () => {
    if (!cashConfirmInvoice || isMarkingCashPaid) return;

    setIsMarkingCashPaid(true);
    try {
      const receipt = await billingService.markInvoiceCashPaid(
        cashConfirmInvoice.id
      );
      setLastPaymentReceipt({
        receiptNumber: receipt.receiptNumber,
        whatsappShareUrl: receipt.whatsappShareUrl,
        actionLabel: 'Send Receipt on WhatsApp',
      });
      showSuccess(`Cash payment recorded. Receipt: ${receipt.receiptNumber}`);
      setCashConfirmInvoice(null);
      window.dispatchEvent(new CustomEvent('smartpg:notifications-refresh'));
      await loadBillingData();
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to mark invoice as cash paid.')
      );
    } finally {
      setIsMarkingCashPaid(false);
    }
  };

  const handleRunDueReminders = async () => {
    if (isRunningReminders) return;
    setIsRunningReminders(true);
    try {
      const summaryData = await billingService.runDueReminders();
      const summaryText = `Scanned ${summaryData.invoicesScanned} invoices • ${summaryData.markedOverdueCount} marked overdue • ${summaryData.remindersSentCount} reminders sent`;
      setReminderBanner({ summaryText });
      showSuccess(summaryText);
      window.dispatchEvent(new CustomEvent('smartpg:notifications-refresh'));
      await loadBillingData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to run due reminders.'));
    } finally {
      setIsRunningReminders(false);
    }
  };

  const handleRemindInvoice = async (invoiceId: number) => {
    if (remindingInvoiceId !== null) return;
    setRemindingInvoiceId(invoiceId);
    try {
      const notification = await billingService.sendSingleInvoiceReminder(
        invoiceId
      );
      setReminderBanner({
        summaryText: notification.message,
        whatsappShareUrl: notification.whatsappShareUrl,
      });
      showSuccess('Payment reminder sent.');
      await loadBillingData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to send reminder.'));
    } finally {
      setRemindingInvoiceId(null);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading billing and invoices..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            {isStaff ? 'Billing & Payments' : 'My Invoices & Payments'}
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            {isStaff
              ? 'Generate monthly rent invoices, track collections, and record payments'
              : 'View your monthly rent invoices and payment receipts'}
          </p>
        </div>

        {isStaff && (
          <div className="flex flex-wrap items-center gap-3">
            <input
              type="month"
              value={billingMonth}
              onChange={(e) => setBillingMonth(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
            />
            <div className="flex flex-col items-end gap-1">
              <button
                type="button"
                disabled={isRunningReminders}
                onClick={handleRunDueReminders}
                className="inline-flex items-center gap-2 rounded-lg border border-amber-300 bg-amber-50 px-4 py-2 text-sm font-semibold text-amber-800 shadow-sm hover:bg-amber-100 disabled:opacity-60"
              >
                <BellRing className="h-4 w-4" />
                {isRunningReminders ? 'Sending...' : 'Send Due Reminders'}
              </button>
              <span className="text-[11px] text-slate-400">
                Auto: Daily, 9:00 AM IST
              </span>
            </div>
            <div className="flex flex-col items-end gap-1">
              <button
                type="button"
                onClick={() => setIsGenerateOpen(true)}
                className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
              >
                <FilePlus2 className="h-4 w-4" />
                Generate Monthly Invoices
              </button>
              <span className="text-[11px] text-slate-400">
                Auto: 1st of month, 12:05 AM IST
              </span>
            </div>
          </div>
        )}
      </div>

      {reminderBanner && (
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-amber-200 bg-amber-50 px-5 py-4 text-sm text-amber-900 shadow-sm">
          <div className="flex items-center gap-3">
            <BellRing className="h-5 w-5 shrink-0 text-amber-600" />
            <p className="font-medium">{reminderBanner.summaryText}</p>
          </div>
          <div className="flex items-center gap-2">
            {reminderBanner.whatsappShareUrl && (
              <a
                href={reminderBanner.whatsappShareUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white shadow-sm hover:bg-emerald-700"
              >
                <MessageCircle className="h-4 w-4" />
                Open WhatsApp
                <ExternalLink className="h-3.5 w-3.5" />
              </a>
            )}
            <button
              type="button"
              onClick={() => setReminderBanner(null)}
              aria-label="Dismiss reminder banner"
              className="rounded-lg p-1.5 text-amber-700 hover:bg-amber-100"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}

      {lastPaymentReceipt && (
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-emerald-200 bg-emerald-50 px-5 py-4 text-sm text-emerald-900 shadow-sm">
          <div className="flex items-center gap-3">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-600" />
            <div>
              <p className="font-semibold">
                Payment Confirmed — Receipt{' '}
                <span className="font-mono">{lastPaymentReceipt.receiptNumber}</span>
              </p>
              <p className="text-xs text-emerald-700">
                Your payment has been recorded and the receipt is ready.
              </p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            {lastPaymentReceipt.whatsappShareUrl && (
              <a
                href={lastPaymentReceipt.whatsappShareUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white shadow-sm hover:bg-emerald-700"
              >
                <MessageCircle className="h-4 w-4" />
                {lastPaymentReceipt.actionLabel}
                <ExternalLink className="h-3.5 w-3.5" />
              </a>
            )}
            <button
              type="button"
              onClick={() => setLastPaymentReceipt(null)}
              aria-label="Dismiss receipt banner"
              className="rounded-lg p-1.5 text-emerald-700 hover:bg-emerald-100"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}

      {isStaff && summary && (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <StatCard
            title="Total Billed"
            value={formatCurrency(summary.totalBilledAmount)}
            subtitle={`${summary.totalInvoices} invoices in ${summary.billingMonth}`}
            icon={Receipt}
            accentClass="bg-indigo-50 text-indigo-600"
          />
          <StatCard
            title="Total Collected"
            value={formatCurrency(summary.totalCollectedAmount)}
            subtitle={`${summary.paidInvoices} paid invoices`}
            icon={CheckCircle2}
            accentClass="bg-emerald-50 text-emerald-600"
          />
          <StatCard
            title="Pending Balance"
            value={formatCurrency(summary.totalPendingAmount)}
            subtitle={`${summary.pendingOrPartialInvoices} pending/partial`}
            icon={IndianRupee}
            accentClass="bg-amber-50 text-amber-600"
          />
        </div>
      )}

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-5 py-3.5">Rent Bill</th>
                {isStaff && <th className="px-5 py-3.5">Tenant & Bed</th>}
                <th className="px-5 py-3.5">Month / Due</th>
                <th className="px-5 py-3.5">Total</th>
                <th className="px-5 py-3.5">Balance Due</th>
                <th className="px-5 py-3.5">Status</th>
                <th className="px-5 py-3.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {invoices.length === 0 ? (
                <tr>
                  <td
                    colSpan={isStaff ? 7 : 6}
                    className="px-5 py-10 text-center text-slate-500"
                  >
                    No invoices found for this period.
                  </td>
                </tr>
              ) : (
                invoices.map((invoice) => (
                  <tr key={invoice.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4 font-semibold text-slate-900">
                      {invoice.invoiceNumber}
                    </td>
                    {isStaff && (
                      <td className="px-5 py-4">
                        <p className="font-medium text-slate-900">
                          {invoice.tenantName}
                        </p>
                        <p className="text-xs text-slate-500">
                          {invoice.propertyName} • {invoice.roomNumber} (
                          {invoice.bedCode})
                        </p>
                      </td>
                    )}
                    <td className="px-5 py-4 text-xs text-slate-600">
                      <p className="font-medium text-slate-900">
                        {invoice.billingMonth}
                      </p>
                      <p>Due {formatDate(invoice.dueDate)}</p>
                    </td>
                    <td className="px-5 py-4 font-medium text-slate-900">
                      {formatCurrency(invoice.totalAmount)}
                    </td>
                    <td className="px-5 py-4 font-semibold text-slate-900">
                      {formatCurrency(invoice.balanceDue)}
                    </td>
                    <td className="px-5 py-4">
                      <StatusBadge status={invoice.status} />
                    </td>
                    <td className="px-5 py-4">
                      <div className="flex items-center justify-end gap-2">
                        {(invoice.status === 'PAID' ||
                          (invoice.payments?.length ?? 0) > 0) && (
                          <button
                            type="button"
                            onClick={() => setInspectingInvoice(invoice)}
                            className="rounded-md border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                          >
                            Receipts ({invoice.payments?.length ?? 0})
                          </button>
                        )}
                        {!isStaff && invoice.status !== 'PAID' && (
                          <button
                            type="button"
                            disabled={payingRazorpayInvoiceId === invoice.id}
                            onClick={() => handleRazorpayPay(invoice)}
                            className="inline-flex items-center gap-1 rounded-md bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60"
                          >
                            <CreditCard className="h-3.5 w-3.5" />
                            {payingRazorpayInvoiceId === invoice.id
                              ? 'Processing...'
                              : `Pay Full Amount (${formatCurrency(invoice.balanceDue)})`}
                          </button>
                        )}
                        {isStaff && invoice.status !== 'PAID' && (
                          <>
                            <button
                              type="button"
                              disabled={remindingInvoiceId === invoice.id}
                              onClick={() => handleRemindInvoice(invoice.id)}
                              className="inline-flex items-center gap-1 rounded-md border border-amber-200 bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-60"
                            >
                              <BellRing className="h-3.5 w-3.5" />
                              {remindingInvoiceId === invoice.id
                                ? 'Sending...'
                                : `Remind${invoice.reminderCount ? ` (${invoice.reminderCount})` : ''}`}
                            </button>
                            <button
                              type="button"
                              onClick={() => setCashConfirmInvoice(invoice)}
                              className="inline-flex items-center gap-1 rounded-md bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700"
                            >
                              <Banknote className="h-3.5 w-3.5" />
                              Mark Paid (Cash)
                            </button>
                            <button
                              type="button"
                              onClick={() => openPaymentModal(invoice)}
                              className="inline-flex items-center gap-1 rounded-md bg-indigo-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-indigo-700"
                            >
                              <CreditCard className="h-3.5 w-3.5" />
                              Record Payment
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <Modal
        isOpen={isGenerateOpen}
        onClose={() => setIsGenerateOpen(false)}
        title="Generate Monthly Invoices"
        subtitle="Creates rent invoices for all active bed allocations"
      >
        <form onSubmit={handleGenerateInvoices} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Billing Month
            </label>
            <input
              type="month"
              required
              value={genMonth}
              onChange={(e) => setGenMonth(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Due Date
            </label>
            <input
              type="date"
              required
              value={dueDate}
              onChange={(e) => setDueDate(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Default Electricity Charges (₹)
            </label>
            <input
              type="number"
              min={0}
              value={electricityCharges}
              onChange={(e) => setElectricityCharges(Number(e.target.value))}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setIsGenerateOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isGenerating}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isGenerating ? 'Generating...' : 'Generate Invoices'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(payingInvoice)}
        onClose={() => setPayingInvoice(null)}
        title="Record Payment"
        subtitle={
          payingInvoice
            ? `${payingInvoice.invoiceNumber} — Balance ${formatCurrency(payingInvoice.balanceDue)}`
            : undefined
        }
      >
        <form onSubmit={handleRecordPayment} className="space-y-4">
          <div className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-3 text-sm">
            <span className="text-slate-600">
              Amount Due (Full Payment Only):{' '}
            </span>
            <span className="font-bold text-indigo-700">
              {formatCurrency(payingInvoice?.balanceDue ?? 0)}
            </span>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Payment Mode
            </label>
            <select
              value={paymentMode}
              onChange={(e) => setPaymentMode(e.target.value as PaymentMode)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              <option value="UPI">UPI</option>
              <option value="CASH">Cash</option>
              <option value="BANK_TRANSFER">Bank Transfer</option>
              <option value="CARD">Card</option>
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Transaction Reference (Optional)
            </label>
            <input
              type="text"
              value={transactionReference}
              onChange={(e) => setTransactionReference(e.target.value)}
              placeholder="UTR / UPI Ref No."
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Remarks (Optional)
            </label>
            <input
              type="text"
              value={remarks}
              onChange={(e) => setRemarks(e.target.value)}
              placeholder="Paid via GPay"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setPayingInvoice(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isRecordingPayment}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isRecordingPayment ? 'Saving...' : 'Save Payment'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(cashConfirmInvoice)}
        onClose={() => !isMarkingCashPaid && setCashConfirmInvoice(null)}
        title="Confirm Cash Payment"
        subtitle={cashConfirmInvoice?.invoiceNumber}
      >
        {cashConfirmInvoice && (
          <div className="space-y-4">
            <p className="text-sm text-slate-700">
              Confirm cash payment of{' '}
              <span className="font-bold text-slate-900">
                {formatCurrency(cashConfirmInvoice.balanceDue)}
              </span>{' '}
              received from{' '}
              <span className="font-semibold text-slate-900">
                {cashConfirmInvoice.tenantName}
              </span>
              ?
            </p>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                disabled={isMarkingCashPaid}
                onClick={() => setCashConfirmInvoice(null)}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={isMarkingCashPaid}
                onClick={handleConfirmCashPaid}
                className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
              >
                {isMarkingCashPaid ? 'Confirming...' : 'Confirm Cash Paid'}
              </button>
            </div>
          </div>
        )}
      </Modal>

      <Modal
        isOpen={Boolean(inspectingInvoice)}
        onClose={() => setInspectingInvoice(null)}
        title={`Invoice ${inspectingInvoice?.invoiceNumber ?? ''}`}
        subtitle="Breakdown and payment receipts"
      >
        {inspectingInvoice && (
          <div className="space-y-4">
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-sm">
              <div className="flex justify-between">
                <span className="text-slate-500">Base Rent</span>
                <span className="font-medium">
                  {formatCurrency(inspectingInvoice.baseRent)}
                </span>
              </div>
              <div className="mt-1.5 flex justify-between">
                <span className="text-slate-500">Electricity Charges</span>
                <span className="font-medium">
                  {formatCurrency(inspectingInvoice.electricityCharges)}
                </span>
              </div>
              <div className="mt-1.5 flex justify-between">
                <span className="text-slate-500">Late Fee</span>
                <span className="font-medium">
                  {formatCurrency(inspectingInvoice.lateFee)}
                </span>
              </div>
              <div className="mt-2 flex justify-between border-t border-slate-200 pt-2 font-semibold text-slate-900">
                <span>Total Amount</span>
                <span>{formatCurrency(inspectingInvoice.totalAmount)}</span>
              </div>
            </div>

            <div>
              <h3 className="mb-2 text-sm font-semibold text-slate-900">
                Payments Recorded
              </h3>
              {!inspectingInvoice.payments ||
              inspectingInvoice.payments.length === 0 ? (
                <p className="text-sm text-slate-500">
                  No payments recorded yet.
                </p>
              ) : (
                <div className="space-y-2">
                  {inspectingInvoice.payments.map((payment) => (
                    <div
                      key={payment.id}
                      className="flex items-center justify-between rounded-lg border border-slate-200 p-3 text-xs"
                    >
                      <div>
                        <p className="font-semibold text-slate-900">
                          {payment.receiptNumber} •{' '}
                          {formatEnumLabel(payment.paymentMode)}
                        </p>
                        <p className="text-slate-500">
                          {formatDateTime(payment.paidAt)}
                          {payment.transactionReference
                            ? ` • Ref: ${payment.transactionReference}`
                            : ''}
                        </p>
                      </div>
                      <span className="text-sm font-bold text-emerald-700">
                        {formatCurrency(payment.amount)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
