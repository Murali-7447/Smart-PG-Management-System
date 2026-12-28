import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  BedDouble,
  Building2,
  CalendarClock,
  CreditCard,
  IndianRupee,
  LogOut,
  Megaphone,
  MessageSquareWarning,
  ReceiptText,
  ShieldCheck,
  TrendingUp,
  UtensilsCrossed,
} from 'lucide-react';
import { Link } from 'react-router-dom';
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
  getCurrentBillingMonth,
  getTodayIsoDate,
} from '../lib/formatters';
import { billingService } from '../services/billingService';
import { exitService } from '../services/exitService';
import { messService } from '../services/messService';
import { operationsService } from '../services/operationsService';
import { propertyService } from '../services/propertyService';
import { tenantService } from '../services/tenantService';
import type {
  ComplaintResponse,
  ExitSettlementResponse,
  FinancialSummaryResponse,
  NoticeResponse,
  PropertyResponse,
  RentInvoiceResponse,
  TenantMealStatusResponse,
  TenantResponse,
  UpcomingVacancyResponse,
} from '../types/api';

function StaffDashboard() {
  const { showError } = useToast();
  const [isLoading, setIsLoading] = useState(true);
  const [summary, setSummary] = useState<FinancialSummaryResponse | null>(null);
  const [properties, setProperties] = useState<PropertyResponse[]>([]);
  const [openComplaints, setOpenComplaints] = useState<ComplaintResponse[]>([]);
  const [notices, setNotices] = useState<NoticeResponse[]>([]);
  const [upcomingVacancies, setUpcomingVacancies] = useState<
    UpcomingVacancyResponse[]
  >([]);

  useEffect(() => {
    const currentMonth = getCurrentBillingMonth();
    Promise.all([
      billingService.getFinancialSummary(currentMonth),
      propertyService.getProperties(),
      operationsService.getComplaints('OPEN'),
      operationsService.getNotices(),
      exitService.getUpcomingVacancies().catch(() => []),
    ])
      .then(
        ([
          summaryData,
          propertyList,
          complaintList,
          noticeList,
          vacancyList,
        ]) => {
          setSummary(summaryData);
          setProperties(propertyList);
          setOpenComplaints(complaintList);
          setNotices(noticeList.slice(0, 4));
          setUpcomingVacancies(vacancyList);
        }
      )
      .catch((error) => {
        showError(extractApiErrorMessage(error, 'Failed to load dashboard.'));
      })
      .finally(() => setIsLoading(false));
  }, [showError]);

  if (isLoading) {
    return <LoadingSpinner label="Loading executive dashboard..." />;
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Operations Dashboard
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          Real-time occupancy, billing collection, and resident support for{' '}
          {summary?.billingMonth || getCurrentBillingMonth()}
        </p>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          title="Bed Occupancy"
          value={`${summary?.occupancyPercentage?.toFixed(1) ?? '0.0'}%`}
          subtitle={`${summary?.occupiedBeds ?? 0} of ${summary?.totalBeds ?? 0} beds occupied`}
          icon={BedDouble}
          accentClass="bg-indigo-50 text-indigo-600"
        />
        <StatCard
          title="Collected This Month"
          value={formatCurrency(summary?.totalCollectedAmount)}
          subtitle={`Billed: ${formatCurrency(summary?.totalBilledAmount)}`}
          icon={IndianRupee}
          accentClass="bg-emerald-50 text-emerald-600"
        />
        <StatCard
          title="Pending Dues"
          value={formatCurrency(summary?.totalPendingAmount)}
          subtitle={`${summary?.pendingOrPartialInvoices ?? 0} unpaid/partial invoices`}
          icon={TrendingUp}
          accentClass="bg-amber-50 text-amber-600"
        />
        <StatCard
          title="Open Complaints"
          value={openComplaints.length}
          subtitle={`${properties.length} active properties`}
          icon={MessageSquareWarning}
          accentClass="bg-rose-50 text-rose-600"
        />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900">
              Properties Overview
            </h2>
            <Link
              to="/properties"
              className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              Manage Beds →
            </Link>
          </div>
          {properties.length === 0 ? (
            <p className="py-6 text-center text-sm text-slate-500">
              No properties added yet.
            </p>
          ) : (
            <div className="space-y-3">
              {properties.map((property) => (
                <div
                  key={property.id}
                  className="flex items-center justify-between rounded-lg border border-slate-100 bg-slate-50 px-4 py-3"
                >
                  <div className="flex items-center gap-3">
                    <Building2 className="h-5 w-5 text-indigo-600" />
                    <div>
                      <p className="text-sm font-semibold text-slate-900">
                        {property.name}
                      </p>
                      <p className="text-xs text-slate-500">
                        {property.city} • {property.genderType}
                      </p>
                    </div>
                  </div>
                  <div className="text-right">
                    <p className="text-sm font-semibold text-emerald-700">
                      {property.availableBeds} / {property.totalBeds} free
                    </p>
                    <p className="text-xs text-slate-400">
                      {property.totalRooms} rooms
                    </p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900">
              Recent Notices
            </h2>
            <Link
              to="/notices"
              className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              View All →
            </Link>
          </div>
          {notices.length === 0 ? (
            <p className="py-6 text-center text-sm text-slate-500">
              No active notices published.
            </p>
          ) : (
            <div className="space-y-3">
              {notices.map((notice) => (
                <div
                  key={notice.id}
                  className="rounded-lg border border-slate-100 bg-slate-50 p-3.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-slate-900">
                      {notice.title}
                    </p>
                    <span className="rounded bg-indigo-50 px-2 py-0.5 text-[11px] font-semibold text-indigo-700">
                      {notice.noticeType}
                    </span>
                  </div>
                  <p className="mt-1 line-clamp-2 text-xs text-slate-600">
                    {notice.content}
                  </p>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
            <CalendarClock className="h-4 w-4 text-amber-600" />
            Available Soon (Notice Period)
          </h2>
          <Link
            to="/tenants"
            className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
          >
            Manage Exits →
          </Link>
        </div>
        {upcomingVacancies.length === 0 ? (
          <p className="py-4 text-center text-sm text-slate-500">
            No residents are currently serving a notice period.
          </p>
        ) : (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2 lg:grid-cols-3">
            {upcomingVacancies.map((vacancy) => (
              <div
                key={vacancy.allocationId}
                className="rounded-lg border border-amber-200 bg-amber-50/60 p-4"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-sm font-semibold text-slate-900">
                      {vacancy.tenantName}
                    </p>
                    <p className="text-xs text-slate-600">
                      {vacancy.propertyName} • Room {vacancy.roomNumber} (
                      {vacancy.bedCode})
                    </p>
                  </div>
                  <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
                    {vacancy.daysRemaining}d left
                  </span>
                </div>
                <p className="mt-2 text-xs text-slate-600">
                  Vacating:{' '}
                  <span className="font-semibold text-slate-900">
                    {formatDate(vacancy.expectedVacateDate)}
                  </span>
                </p>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}

function TenantDashboard() {
  const { showSuccess, showError } = useToast();
  const [isLoading, setIsLoading] = useState(true);
  const [profile, setProfile] = useState<TenantResponse | null>(null);
  const [invoices, setInvoices] = useState<RentInvoiceResponse[]>([]);
  const [complaints, setComplaints] = useState<ComplaintResponse[]>([]);
  const [notices, setNotices] = useState<NoticeResponse[]>([]);
  const [settlement, setSettlement] = useState<ExitSettlementResponse | null>(
    null
  );
  const [todayMeals, setTodayMeals] = useState<TenantMealStatusResponse[]>([]);

  const [isNoticeModalOpen, setIsNoticeModalOpen] = useState(false);
  const [expectedVacateDate, setExpectedVacateDate] = useState(getTodayIsoDate());
  const [noticeReason, setNoticeReason] = useState('');
  const [isSubmittingNotice, setIsSubmittingNotice] = useState(false);
  const [isWithdrawingNotice, setIsWithdrawingNotice] = useState(false);

  const loadTenantDashboard = useCallback(async () => {
    try {
      const [
        profileData,
        invoiceList,
        complaintList,
        noticeList,
        settlementData,
        dailyMeals,
      ] = await Promise.all([
        tenantService.getMyProfile().catch(() => null),
        billingService.getMyInvoices().catch(() => []),
        operationsService.getMyComplaints().catch(() => []),
        operationsService.getNotices().catch(() => []),
        exitService.getMySettlement().catch(() => null),
        messService.getMyDailyMeals().catch(() => []),
      ]);
      setProfile(profileData);
      setInvoices(invoiceList);
      setComplaints(complaintList);
      setNotices(noticeList.slice(0, 4));
      setSettlement(settlementData);
      setTodayMeals(dailyMeals);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load your summary.'));
    } finally {
      setIsLoading(false);
    }
  }, [showError]);

  useEffect(() => {
    loadTenantDashboard();
  }, [loadTenantDashboard]);

  const handleInitiateNotice = async (event: FormEvent) => {
    event.preventDefault();
    if (isSubmittingNotice) return;
    setIsSubmittingNotice(true);
    try {
      await exitService.initiateNotice({
        expectedVacateDate,
        reason: noticeReason.trim() || undefined,
      });
      showSuccess('Move-out notice submitted successfully.');
      setIsNoticeModalOpen(false);
      setNoticeReason('');
      await loadTenantDashboard();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to submit notice.'));
    } finally {
      setIsSubmittingNotice(false);
    }
  };

  const handleWithdrawNotice = async () => {
    if (isWithdrawingNotice) return;
    setIsWithdrawingNotice(true);
    try {
      await exitService.withdrawNotice();
      showSuccess('Move-out notice withdrawn.');
      await loadTenantDashboard();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to withdraw notice.'));
    } finally {
      setIsWithdrawingNotice(false);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading your resident dashboard..." />;
  }

  const totalDue = invoices.reduce((sum, inv) => sum + inv.balanceDue, 0);
  const openTickets = complaints.filter(
    (c) => c.status === 'OPEN' || c.status === 'IN_PROGRESS'
  ).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            My Resident Dashboard
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Your room allocation, rent balance, and recent notices
          </p>
        </div>

        {profile?.activeAllocationId &&
          profile.allocationStatus !== 'NOTICE_PERIOD' && (
            <button
              type="button"
              onClick={() => setIsNoticeModalOpen(true)}
              className="inline-flex items-center gap-2 rounded-lg border border-amber-300 bg-amber-50 px-4 py-2 text-sm font-semibold text-amber-800 hover:bg-amber-100"
            >
              <LogOut className="h-4 w-4" />
              Give Move-Out Notice
            </button>
          )}
      </div>

      {profile?.allocationStatus === 'NOTICE_PERIOD' && (
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-amber-200 bg-amber-50 px-5 py-4 text-sm text-amber-900 shadow-sm">
          <div className="flex items-center gap-3">
            <CalendarClock className="h-5 w-5 shrink-0 text-amber-600" />
            <div>
              <p className="font-semibold">
                Notice Period Active — Vacating on{' '}
                {formatDate(profile.expectedVacateDate)}
              </p>
              <p className="text-xs text-amber-700">
                Notice submitted on {formatDate(profile.noticeDate)}. You can
                withdraw it anytime before final settlement.
              </p>
            </div>
          </div>
          <button
            type="button"
            disabled={isWithdrawingNotice}
            onClick={handleWithdrawNotice}
            className="rounded-lg border border-amber-300 bg-white px-3.5 py-2 text-xs font-semibold text-amber-900 hover:bg-amber-100 disabled:opacity-60"
          >
            {isWithdrawingNotice ? 'Withdrawing...' : 'Withdraw Notice'}
          </button>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          title="Assigned Bed"
          value={
            profile?.bedCode
              ? `${profile.roomNumber} (${profile.bedCode})`
              : 'Unassigned'
          }
          subtitle={profile?.propertyName || 'Pending bed allocation'}
          icon={BedDouble}
          accentClass="bg-indigo-50 text-indigo-600"
        />
        <StatCard
          title="Monthly Rent"
          value={
            profile?.monthlyRent ? formatCurrency(profile.monthlyRent) : '—'
          }
          subtitle={`KYC: ${profile?.kycStatus ?? 'PENDING'}`}
          icon={ShieldCheck}
          accentClass="bg-emerald-50 text-emerald-600"
        />
        <StatCard
          title="Total Balance Due"
          value={formatCurrency(totalDue)}
          subtitle={`${invoices.length} total invoices`}
          icon={CreditCard}
          accentClass="bg-amber-50 text-amber-600"
        />
        <StatCard
          title="Active Complaints"
          value={openTickets}
          subtitle={`${complaints.length} total tickets`}
          icon={MessageSquareWarning}
          accentClass="bg-rose-50 text-rose-600"
        />
      </div>

      {todayMeals.length > 0 && (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
              <UtensilsCrossed className="h-4 w-4 text-indigo-600" />
              Today&apos;s Menu
            </h2>
            <Link
              to="/mess"
              className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              Manage / Skip Meals →
            </Link>
          </div>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
            {todayMeals.map((meal) => (
              <div
                key={meal.mealType}
                className="rounded-lg border border-slate-100 bg-slate-50 p-3.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-bold uppercase tracking-wide text-indigo-700">
                    {meal.mealType}
                  </span>
                  <span
                    className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                      meal.skipped
                        ? 'bg-amber-100 text-amber-800'
                        : 'bg-emerald-100 text-emerald-700'
                    }`}
                  >
                    {meal.skipped ? 'Skipped' : 'Eating'}
                  </span>
                </div>
                <p className="mt-1.5 line-clamp-2 text-xs text-slate-700">
                  {meal.menuItems}
                </p>
                <p className="mt-1 text-[11px] text-slate-400">
                  {meal.servingWindow}
                </p>
              </div>
            ))}
          </div>
        </section>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <h2 className="mb-4 text-base font-semibold text-slate-900">
            Resident Profile
          </h2>
          {!profile ? (
            <p className="text-sm text-slate-500">
              Your tenant onboarding profile has not been created by staff yet.
            </p>
          ) : (
            <dl className="grid grid-cols-2 gap-4 text-sm">
              <div>
                <dt className="text-xs text-slate-500">Full Name</dt>
                <dd className="font-medium text-slate-900">{profile.fullName}</dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">KYC Status</dt>
                <dd className="mt-0.5">
                  <StatusBadge status={profile.kycStatus} />
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">ID Proof</dt>
                <dd className="font-medium text-slate-900">
                  {profile.idProofType} ({profile.idProofNumber})
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Joining Date</dt>
                <dd className="font-medium text-slate-900">
                  {formatDate(profile.joiningDate)}
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Emergency Contact</dt>
                <dd className="font-medium text-slate-900">
                  {profile.emergencyContactName} ({profile.emergencyContactPhone})
                </dd>
              </div>
              <div>
                <dt className="text-xs text-slate-500">Occupation / College</dt>
                <dd className="font-medium text-slate-900">
                  {profile.occupationOrCollege || '—'}
                </dd>
              </div>
            </dl>
          )}
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
              <Megaphone className="h-4 w-4 text-indigo-600" />
              Notice Board
            </h2>
            <Link
              to="/notices"
              className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
            >
              View All →
            </Link>
          </div>
          {notices.length === 0 ? (
            <p className="py-6 text-center text-sm text-slate-500">
              No active notices right now.
            </p>
          ) : (
            <div className="space-y-3">
              {notices.map((notice) => (
                <div
                  key={notice.id}
                  className="rounded-lg border border-slate-100 bg-slate-50 p-3.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-slate-900">
                      {notice.title}
                    </p>
                    <span className="text-[11px] text-slate-400">
                      {formatDate(notice.createdAt)}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-slate-600">{notice.content}</p>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>

      {settlement && (
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
            <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
              <ReceiptText className="h-4 w-4 text-indigo-600" />
              Final Exit Settlement Ledger
            </h2>
            <StatusBadge status={settlement.refundStatus} />
          </div>
          <div className="grid grid-cols-2 gap-4 text-sm sm:grid-cols-3 lg:grid-cols-6">
            <div>
              <p className="text-xs text-slate-500">Security Deposit</p>
              <p className="font-semibold text-slate-900">
                {formatCurrency(settlement.securityDepositPaid)}
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Unpaid Dues</p>
              <p className="font-semibold text-rose-700">
                -{formatCurrency(settlement.unpaidInvoiceDues)}
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Short-Notice Penalty</p>
              <p className="font-semibold text-rose-700">
                -{formatCurrency(settlement.shortNoticePenalty)}
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Damage Deductions</p>
              <p className="font-semibold text-rose-700">
                -{formatCurrency(settlement.damageDeductions)}
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Net Refund</p>
              <p className="font-bold text-emerald-700">
                {formatCurrency(settlement.netRefundAmount)}
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500">Additional Payable</p>
              <p className="font-bold text-amber-700">
                {formatCurrency(settlement.additionalAmountPayable)}
              </p>
            </div>
          </div>
          {settlement.refundTransactionReference && (
            <p className="mt-3 text-xs text-emerald-700">
              Refund Reference:{' '}
              <span className="font-mono font-semibold">
                {settlement.refundTransactionReference}
              </span>
            </p>
          )}
        </section>
      )}

      <Modal
        isOpen={isNoticeModalOpen}
        onClose={() => !isSubmittingNotice && setIsNoticeModalOpen(false)}
        title="Give Move-Out Notice"
        subtitle="Serving at least 30 days notice avoids the short-notice penalty"
      >
        <form onSubmit={handleInitiateNotice} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Expected Vacate Date
            </label>
            <input
              type="date"
              required
              value={expectedVacateDate}
              onChange={(e) => setExpectedVacateDate(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Reason (Optional)
            </label>
            <textarea
              rows={3}
              maxLength={500}
              value={noticeReason}
              onChange={(e) => setNoticeReason(e.target.value)}
              placeholder="e.g. Relocating to another city"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              disabled={isSubmittingNotice}
              onClick={() => setIsNoticeModalOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmittingNotice}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSubmittingNotice ? 'Submitting...' : 'Submit Notice'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}

export function DashboardPage() {
  const { isStaff } = useAuth();
  return isStaff ? <StaffDashboard /> : <TenantDashboard />;
}
