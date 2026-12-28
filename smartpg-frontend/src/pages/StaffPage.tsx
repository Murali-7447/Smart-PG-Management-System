import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Power, ShieldCheck, UserPlus } from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import { formatDate } from '../lib/formatters';
import { staffService } from '../services/staffService';
import type { WardenResponse } from '../types/api';

export function StaffPage() {
  const { showSuccess, showError } = useToast();

  const [wardens, setWardens] = useState<WardenResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [togglingId, setTogglingId] = useState<number | null>(null);

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const loadWardens = useCallback(async () => {
    setIsLoading(true);
    try {
      const list = await staffService.getWardens();
      setWardens(list);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load wardens.'));
    } finally {
      setIsLoading(false);
    }
  }, [showError]);

  useEffect(() => {
    loadWardens();
  }, [loadWardens]);

  const handleCreateWarden = async (event: FormEvent) => {
    event.preventDefault();
    setIsSubmitting(true);
    try {
      const created = await staffService.createWarden({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
      });
      showSuccess(`Warden "${created.fullName}" created.`);
      setIsCreateOpen(false);
      setFullName('');
      setEmail('');
      setPhone('');
      setPassword('');
      await loadWardens();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to create warden.'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleToggleStatus = async (warden: WardenResponse) => {
    setTogglingId(warden.id);
    try {
      const updated = await staffService.toggleWardenStatus(warden.id);
      showSuccess(
        `${updated.fullName} is now ${updated.active ? 'Active' : 'Inactive'}.`
      );
      await loadWardens();
    } catch (error) {
      showError(
        extractApiErrorMessage(error, 'Failed to update warden status.')
      );
    } finally {
      setTogglingId(null);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading staff wardens..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Staff & Wardens
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Create warden accounts and manage active access for your properties
          </p>
        </div>

        <button
          type="button"
          onClick={() => setIsCreateOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
        >
          <UserPlus className="h-4 w-4" />+ Add Warden
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <tr>
                <th className="px-5 py-3.5">Warden Name</th>
                <th className="px-5 py-3.5">Email</th>
                <th className="px-5 py-3.5">Phone</th>
                <th className="px-5 py-3.5">Status</th>
                <th className="px-5 py-3.5">Added On</th>
                <th className="px-5 py-3.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {wardens.length === 0 ? (
                <tr>
                  <td
                    colSpan={6}
                    className="px-5 py-10 text-center text-slate-500"
                  >
                    No wardens created yet. Click &ldquo;+ Add Warden&rdquo; to
                    add one.
                  </td>
                </tr>
              ) : (
                wardens.map((warden) => (
                  <tr key={warden.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-4">
                      <div className="flex items-center gap-2 font-semibold text-slate-900">
                        <ShieldCheck className="h-4 w-4 text-indigo-600" />
                        <span>{warden.fullName}</span>
                      </div>
                    </td>
                    <td className="px-5 py-4 text-slate-600">{warden.email}</td>
                    <td className="px-5 py-4 text-slate-600">{warden.phone}</td>
                    <td className="px-5 py-4">
                      <StatusBadge
                        status={warden.active ? 'ACTIVE' : 'CLOSED'}
                      />
                    </td>
                    <td className="px-5 py-4 text-xs text-slate-500">
                      {formatDate(warden.createdAt)}
                    </td>
                    <td className="px-5 py-4 text-right">
                      <button
                        type="button"
                        disabled={togglingId === warden.id}
                        onClick={() => handleToggleStatus(warden)}
                        className={`inline-flex items-center gap-1.5 rounded-md border px-3 py-1.5 text-xs font-semibold transition-colors disabled:opacity-60 ${
                          warden.active
                            ? 'border-rose-200 bg-rose-50 text-rose-700 hover:bg-rose-100'
                            : 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                        }`}
                      >
                        <Power className="h-3.5 w-3.5" />
                        <span>{warden.active ? 'Deactivate' : 'Activate'}</span>
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <Modal
        isOpen={isCreateOpen}
        onClose={() => setIsCreateOpen(false)}
        title="Add New Warden"
        subtitle="Create a staff warden account with property operations access"
      >
        <form onSubmit={handleCreateWarden} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Full Name
            </label>
            <input
              type="text"
              required
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Ramesh Kumar"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Email Address
            </label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="warden@smartpg.com"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Phone Number
              </label>
              <input
                type="tel"
                required
                minLength={10}
                maxLength={15}
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="9876543210"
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
                placeholder="Minimum 6 characters"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setIsCreateOpen(false)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isSubmitting ? 'Creating...' : 'Create Warden'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
