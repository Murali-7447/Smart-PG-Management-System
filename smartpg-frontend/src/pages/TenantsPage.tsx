import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { BedDouble, Check, LogOut, UserPlus, X } from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import {
  formatCurrency,
  formatDate,
  getTodayIsoDate,
} from '../lib/formatters';
import { propertyService } from '../services/propertyService';
import { exitService } from '../services/exitService';
import { tenantService } from '../services/tenantService';
import type {
  BedResponse,
  ExitSettlementResponse,
  KycStatus,
  PropertyResponse,
  RoomResponse,
  TenantResponse,
} from '../types/api';

export function TenantsPage() {
  const { showSuccess, showError } = useToast();

  const [tenants, setTenants] = useState<TenantResponse[]>([]);
  const [properties, setProperties] = useState<PropertyResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);

  const [isOnboardOpen, setIsOnboardOpen] = useState(false);
  const [allocatingTenant, setAllocatingTenant] =
    useState<TenantResponse | null>(null);
  const [vacatingTenant, setVacatingTenant] = useState<TenantResponse | null>(
    null
  );

  // Onboard form state
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [idProofType, setIdProofType] = useState('AADHAAR');
  const [idProofNumber, setIdProofNumber] = useState('');
  const [emergencyContactName, setEmergencyContactName] = useState('');
  const [emergencyContactPhone, setEmergencyContactPhone] = useState('');
  const [occupationOrCollege, setOccupationOrCollege] = useState('');
  const [joiningDate, setJoiningDate] = useState(getTodayIsoDate());
  const [isOnboarding, setIsOnboarding] = useState(false);

  // Allocation form state
  const [allocPropertyId, setAllocPropertyId] = useState<number | ''>('');
  const [allocRooms, setAllocRooms] = useState<RoomResponse[]>([]);
  const [selectedBedId, setSelectedBedId] = useState<number | ''>('');
  const [checkInDate, setCheckInDate] = useState(getTodayIsoDate());
  const [customMonthlyRent, setCustomMonthlyRent] = useState('');
  const [securityDepositPaid, setSecurityDepositPaid] = useState('');
  const [isAllocating, setIsAllocating] = useState(false);

  // Exit settlement modal state
  const [checkOutDate, setCheckOutDate] = useState(getTodayIsoDate());
  const [damageDeductions, setDamageDeductions] = useState(0);
  const [waiveShortNoticePenalty, setWaiveShortNoticePenalty] = useState(false);
  const [deductionNotes, setDeductionNotes] = useState('');
  const [markBedForMaintenance, setMarkBedForMaintenance] = useState(false);
  const [settlementPreview, setSettlementPreview] =
    useState<ExitSettlementResponse | null>(null);
  const [isLoadingPreview, setIsLoadingPreview] = useState(false);
  const [completedSettlement, setCompletedSettlement] =
    useState<ExitSettlementResponse | null>(null);
  const [refundTxRef, setRefundTxRef] = useState('');
  const [isMarkingRefunded, setIsMarkingRefunded] = useState(false);
  const [isVacating, setIsVacating] = useState(false);

  const loadData = useCallback(async () => {
    setIsLoading(true);
    try {
      const [tenantList, propertyList] = await Promise.all([
        tenantService.getAllTenants(),
        propertyService.getProperties(),
      ]);
      setTenants(tenantList);
      setProperties(propertyList);
      if (propertyList.length > 0 && allocPropertyId === '') {
        setAllocPropertyId(propertyList[0].id);
      }
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load tenants.'));
    } finally {
      setIsLoading(false);
    }
  }, [showError, allocPropertyId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (!allocatingTenant || allocPropertyId === '') return;
    propertyService
      .getPropertyRooms(Number(allocPropertyId))
      .then((rooms) => {
        setAllocRooms(rooms);
        const firstAvailableBed = rooms
          .flatMap((r) => r.beds)
          .find((b) => b.status === 'AVAILABLE');
        setSelectedBedId(firstAvailableBed ? firstAvailableBed.id : '');
      })
      .catch((error) =>
        showError(extractApiErrorMessage(error, 'Failed to load rooms.'))
      );
  }, [allocatingTenant, allocPropertyId, showError]);

  const handleOnboard = async (event: FormEvent) => {
    event.preventDefault();
    setIsOnboarding(true);
    try {
      const created = await tenantService.onboardTenant({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
        idProofType,
        idProofNumber: idProofNumber.trim(),
        emergencyContactName: emergencyContactName.trim(),
        emergencyContactPhone: emergencyContactPhone.trim(),
        occupationOrCollege: occupationOrCollege.trim() || undefined,
        joiningDate,
      });
      showSuccess(`Tenant "${created.fullName}" onboarded.`);
      setIsOnboardOpen(false);
      setFullName('');
      setEmail('');
      setPhone('');
      setPassword('');
      setIdProofNumber('');
      setEmergencyContactName('');
      setEmergencyContactPhone('');
      setOccupationOrCollege('');
      await loadData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to onboard tenant.'));
    } finally {
      setIsOnboarding(false);
    }
  };

  const handleKycUpdate = async (tenantId: number, status: KycStatus) => {
    try {
      await tenantService.updateKycStatus(tenantId, status);
      showSuccess(`KYC status updated to ${status}.`);
      await loadData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to update KYC status.'));
    }
  };

  const handleAllocateBed = async (event: FormEvent) => {
    event.preventDefault();
    if (!allocatingTenant || selectedBedId === '') return;

    setIsAllocating(true);
    try {
      await tenantService.allocateBed({
        tenantId: allocatingTenant.tenantId,
        bedId: Number(selectedBedId),
        checkInDate,
        customMonthlyRent: customMonthlyRent
          ? Number(customMonthlyRent)
          : undefined,
        securityDepositPaid: securityDepositPaid
          ? Number(securityDepositPaid)
          : undefined,
      });
      showSuccess(`Bed allocated to ${allocatingTenant.fullName}.`);
      setAllocatingTenant(null);
      setCustomMonthlyRent('');
      setSecurityDepositPaid('');
      await loadData();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to allocate bed.'));
    } finally {
      setIsAllocating(false);
    }
  };

  useEffect(() => {
    if (!vacatingTenant?.activeAllocationId || completedSettlement) return;
    setIsLoadingPreview(true);
    exitService
      .previewSettlement(vacatingTenant.activeAllocationId, {
        actualCheckOutDate: checkOutDate,
        damageDeductions: Number(damageDeductions) || 0,
        waiveShortNoticePenalty,
      })
      .then((preview) => setSettlementPreview(preview))
      .catch((error) =>
        showError(
          extractApiErrorMessage(error, 'Failed to calculate exit preview.')
        )
      )
      .finally(() => setIsLoadingPreview(false));
  }, [
    vacatingTenant,
    checkOutDate,
    damageDeductions,
    waiveShortNoticePenalty,
    completedSettlement,
    showError,
  ]);

  const openSettlementModal = (tenant: TenantResponse) => {
    setVacatingTenant(tenant);
    setCheckOutDate(getTodayIsoDate());
    setDamageDeductions(0);
    setWaiveShortNoticePenalty(false);
    setDeductionNotes('');
    setMarkBedForMaintenance(false);
    setSettlementPreview(null);
    setCompletedSettlement(null);
    setRefundTxRef('');
  };

  const handleVacateBed = async (event: FormEvent) => {
    event.preventDefault();
    if (!vacatingTenant?.activeAllocationId || isVacating) return;

    setIsVacating(true);
    try {
      const settled = await exitService.completeSettlement(
        vacatingTenant.activeAllocationId,
        {
          actualCheckOutDate: checkOutDate,
          damageDeductions: Number(damageDeductions) || 0,
          waiveShortNoticePenalty,
          deductionNotes: deductionNotes.trim() || undefined,
          markBedForMaintenance,
        }
      );
      showSuccess(`${vacatingTenant.fullName} settled and vacated.`);
      setCompletedSettlement(settled);
      await loadData();
      if (settled.refundStatus !== 'PENDING_REFUND') {
        setVacatingTenant(null);
      }
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to complete settlement.'));
    } finally {
      setIsVacating(false);
    }
  };

  const handleMarkRefundTransferred = async (event: FormEvent) => {
    event.preventDefault();
    if (!completedSettlement?.id || !refundTxRef.trim() || isMarkingRefunded)
      return;

    setIsMarkingRefunded(true);
    try {
      await exitService.markRefunded(completedSettlement.id, {
        transactionReference: refundTxRef.trim(),
      });
      showSuccess('Security deposit refund marked as transferred.');
      setVacatingTenant(null);
      setCompletedSettlement(null);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to mark refund paid.'));
    } finally {
      setIsMarkingRefunded(false);
    }
  };

  const availableBedOptions: Array<{
    roomNumber: string;
    rent: number;
    bed: BedResponse;
  }> = allocRooms.flatMap((room) =>
    room.beds
      .filter((bed) => bed.status === 'AVAILABLE')
      .map((bed) => ({
        roomNumber: room.roomNumber,
        rent: room.monthlyRentPerBed,
        bed,
      }))
  );

  if (isLoading) {
    return <LoadingSpinner label="Loading tenants..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Tenants & Bed Allocations
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Onboard residents, verify KYC documents, and allocate or vacate beds
          </p>
        </div>

        <button
          type="button"
          onClick={() => setIsOnboardOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          <UserPlus className="h-4 w-4" />
          Onboard Tenant
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-5 py-3.5">Resident</th>
                <th className="px-5 py-3.5">ID Proof & KYC</th>
                <th className="px-5 py-3.5">Bed Allocation</th>
                <th className="px-5 py-3.5">Joined</th>
                <th className="px-5 py-3.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {tenants.length === 0 ? (
                <tr>
                  <td
                    colSpan={5}
                    className="px-5 py-10 text-center text-slate-500"
                  >
                    No tenants onboarded yet.
                  </td>
                </tr>
              ) : (
                tenants.map((tenant) => (
                  <tr key={tenant.tenantId} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">
                      <p className="font-semibold text-slate-900">
                        {tenant.fullName}
                      </p>
                      <p className="text-xs text-slate-500">
                        {tenant.email} • {tenant.phone}
                      </p>
                    </td>
                    <td className="px-5 py-4">
                      <div className="flex items-center gap-2">
                        <StatusBadge status={tenant.kycStatus} />
                        <span className="text-xs text-slate-500">
                          {tenant.idProofType}: {tenant.idProofNumber}
                        </span>
                      </div>
                    </td>
                    <td className="px-5 py-4">
                      {tenant.activeAllocationId ? (
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="font-medium text-slate-900">
                              {tenant.propertyName} — {tenant.roomNumber} (
                              {tenant.bedCode})
                            </p>
                            {tenant.allocationStatus === 'NOTICE_PERIOD' && (
                              <StatusBadge status="NOTICE_PERIOD" />
                            )}
                          </div>
                          <p className="text-xs text-slate-500">
                            Rent: {formatCurrency(tenant.monthlyRent)}/mo
                            {tenant.expectedVacateDate
                              ? ` • Vacating ${formatDate(tenant.expectedVacateDate)}`
                              : ''}
                          </p>
                        </div>
                      ) : (
                        <span className="text-xs font-medium text-amber-700">
                          Unassigned
                        </span>
                      )}
                    </td>
                    <td className="px-5 py-4 text-xs text-slate-600">
                      {formatDate(tenant.joiningDate)}
                    </td>
                    <td className="px-5 py-4">
                      <div className="flex items-center justify-end gap-2">
                        {tenant.kycStatus !== 'VERIFIED' && (
                          <button
                            type="button"
                            onClick={() =>
                              handleKycUpdate(tenant.tenantId, 'VERIFIED')
                            }
                            className="inline-flex items-center gap-1 rounded-md border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                          >
                            <Check className="h-3.5 w-3.5" />
                            Verify
                          </button>
                        )}
                        {tenant.kycStatus === 'PENDING' && (
                          <button
                            type="button"
                            onClick={() =>
                              handleKycUpdate(tenant.tenantId, 'REJECTED')
                            }
                            className="inline-flex items-center gap-1 rounded-md border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                          >
                            <X className="h-3.5 w-3.5" />
                            Reject
                          </button>
                        )}
                        {tenant.activeAllocationId ? (
                          <button
                            type="button"
                            onClick={() => openSettlementModal(tenant)}
                            className="inline-flex items-center gap-1 rounded-md border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                          >
                            <LogOut className="h-3.5 w-3.5" />
                            Settle & Vacate
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() => setAllocatingTenant(tenant)}
                            className="inline-flex items-center gap-1 rounded-md bg-indigo-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-indigo-700"
                          >
                            <BedDouble className="h-3.5 w-3.5" />
                            Allocate Bed
                          </button>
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
        isOpen={isOnboardOpen}
        onClose={() => setIsOnboardOpen(false)}
        title="Onboard New Tenant"
        subtitle="Creates a tenant user account and KYC profile"
        maxWidthClass="max-w-2xl"
      >
        <form onSubmit={handleOnboard} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Full Name
              </label>
              <input
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Email
              </label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Phone
              </label>
              <input
                type="tel"
                required
                minLength={10}
                maxLength={15}
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Initial Password
              </label>
              <input
                type="password"
                required
                minLength={6}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                ID Proof Type
              </label>
              <select
                value={idProofType}
                onChange={(e) => setIdProofType(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="AADHAAR">Aadhaar</option>
                <option value="PAN">PAN</option>
                <option value="PASSPORT">Passport</option>
              </select>
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                ID Proof Number
              </label>
              <input
                type="text"
                required
                value={idProofNumber}
                onChange={(e) => setIdProofNumber(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Emergency Contact Name
              </label>
              <input
                type="text"
                required
                value={emergencyContactName}
                onChange={(e) => setEmergencyContactName(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Emergency Contact Phone
              </label>
              <input
                type="tel"
                required
                value={emergencyContactPhone}
                onChange={(e) => setEmergencyContactPhone(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Occupation / College
              </label>
              <input
                type="text"
                value={occupationOrCollege}
                onChange={(e) => setOccupationOrCollege(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Joining Date
              </label>
              <input
                type="date"
                required
                value={joiningDate}
                onChange={(e) => setJoiningDate(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setIsOnboardOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isOnboarding}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isOnboarding ? 'Onboarding...' : 'Onboard Tenant'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(allocatingTenant)}
        onClose={() => setAllocatingTenant(null)}
        title="Allocate Bed"
        subtitle={
          allocatingTenant
            ? `Assigning a bed to ${allocatingTenant.fullName}`
            : undefined
        }
      >
        <form onSubmit={handleAllocateBed} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Property
            </label>
            <select
              value={allocPropertyId}
              onChange={(e) => setAllocPropertyId(Number(e.target.value))}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              {properties.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} ({p.availableBeds} available)
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Available Bed
            </label>
            <select
              required
              value={selectedBedId}
              onChange={(e) => setSelectedBedId(Number(e.target.value))}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              {availableBedOptions.length === 0 ? (
                <option value="">No available beds in this property</option>
              ) : (
                availableBedOptions.map((item) => (
                  <option key={item.bed.id} value={item.bed.id}>
                    Room {item.roomNumber} — Bed {item.bed.bedCode} (
                    {formatCurrency(item.rent)}/mo)
                  </option>
                ))
              )}
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Check-In Date
            </label>
            <input
              type="date"
              required
              value={checkInDate}
              onChange={(e) => setCheckInDate(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Custom Rent (Optional)
              </label>
              <input
                type="number"
                min={0}
                value={customMonthlyRent}
                onChange={(e) => setCustomMonthlyRent(e.target.value)}
                placeholder="Room default"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Deposit Paid (Optional)
              </label>
              <input
                type="number"
                min={0}
                value={securityDepositPaid}
                onChange={(e) => setSecurityDepositPaid(e.target.value)}
                placeholder="Room default"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setAllocatingTenant(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isAllocating || selectedBedId === ''}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isAllocating ? 'Allocating...' : 'Confirm Allocation'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(vacatingTenant)}
        onClose={() => !isVacating && !isMarkingRefunded && setVacatingTenant(null)}
        title={
          completedSettlement
            ? 'Security Deposit Refund Pending'
            : 'Exit Settlement & Vacate'
        }
        subtitle={
          vacatingTenant
            ? `${vacatingTenant.fullName} — ${vacatingTenant.propertyName} (${vacatingTenant.bedCode})`
            : undefined
        }
        maxWidthClass="max-w-lg"
      >
        {completedSettlement ? (
          <form onSubmit={handleMarkRefundTransferred} className="space-y-4">
            <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900">
              <p className="font-semibold">
                Allocation vacated & settlement recorded.
              </p>
              <p className="mt-1 text-xs">
                Net Refund Due:{' '}
                <span className="font-bold">
                  {formatCurrency(completedSettlement.netRefundAmount)}
                </span>
              </p>
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Mark Refund Transferred (UPI / Bank Reference)
              </label>
              <input
                type="text"
                required
                value={refundTxRef}
                onChange={(e) => setRefundTxRef(e.target.value)}
                placeholder="e.g. UTR-9988776655"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                onClick={() => {
                  setVacatingTenant(null);
                  setCompletedSettlement(null);
                }}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Close
              </button>
              <button
                type="submit"
                disabled={isMarkingRefunded}
                className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
              >
                {isMarkingRefunded ? 'Saving...' : 'Mark Refund Transferred'}
              </button>
            </div>
          </form>
        ) : (
          <form onSubmit={handleVacateBed} className="space-y-4">
            <div className="grid grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Actual Check-Out Date
                </label>
                <input
                  type="date"
                  required
                  value={checkOutDate}
                  onChange={(e) => setCheckOutDate(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Damage Deductions (₹)
                </label>
                <input
                  type="number"
                  min={0}
                  step="0.01"
                  value={damageDeductions}
                  onChange={(e) => setDamageDeductions(Number(e.target.value))}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>
            </div>

            <div className="space-y-2">
              <label className="flex items-center gap-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={waiveShortNoticePenalty}
                  onChange={(e) => setWaiveShortNoticePenalty(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
                Waive short-notice penalty (&lt; 30 days)
              </label>
              <label className="flex items-center gap-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={markBedForMaintenance}
                  onChange={(e) => setMarkBedForMaintenance(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
                Mark bed for Maintenance after vacate
              </label>
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">
                Deduction Notes (Optional)
              </label>
              <input
                type="text"
                maxLength={500}
                value={deductionNotes}
                onChange={(e) => setDeductionNotes(e.target.value)}
                placeholder="e.g. Wall repainting / key replacement"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-sm">
              {isLoadingPreview || !settlementPreview ? (
                <p className="text-xs text-slate-500">
                  Calculating settlement breakdown...
                </p>
              ) : (
                <div className="space-y-1.5">
                  <div className="flex justify-between">
                    <span className="text-slate-600">Security Deposit Paid</span>
                    <span className="font-semibold text-slate-900">
                      {formatCurrency(settlementPreview.securityDepositPaid)}
                    </span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-600">Unpaid Invoice Dues</span>
                    <span className="font-medium text-rose-700">
                      -{formatCurrency(settlementPreview.unpaidInvoiceDues)}
                    </span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-600">
                      Short-Notice Penalty ({settlementPreview.noticeDaysServed}d
                      notice)
                    </span>
                    <span className="font-medium text-rose-700">
                      -{formatCurrency(settlementPreview.shortNoticePenalty)}
                    </span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-600">Damage Deductions</span>
                    <span className="font-medium text-rose-700">
                      -{formatCurrency(settlementPreview.damageDeductions)}
                    </span>
                  </div>
                  <div className="mt-2 flex justify-between border-t border-slate-200 pt-2 font-bold">
                    {settlementPreview.additionalAmountPayable > 0 ? (
                      <>
                        <span className="text-amber-800">
                          Additional Amount Payable
                        </span>
                        <span className="text-amber-800">
                          {formatCurrency(
                            settlementPreview.additionalAmountPayable
                          )}
                        </span>
                      </>
                    ) : (
                      <>
                        <span className="text-emerald-800">Net Refund Due</span>
                        <span className="text-emerald-800">
                          {formatCurrency(settlementPreview.netRefundAmount)}
                        </span>
                      </>
                    )}
                  </div>
                </div>
              )}
            </div>

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="button"
                disabled={isVacating}
                onClick={() => setVacatingTenant(null)}
                className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={isVacating}
                className="rounded-lg bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-60"
              >
                {isVacating ? 'Settling...' : 'Confirm Settle & Vacate'}
              </button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
}
