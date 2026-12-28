import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { MessageSquarePlus, Wrench } from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { StatusBadge } from '../components/ui/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import { formatDateTime, formatEnumLabel } from '../lib/formatters';
import { operationsService } from '../services/operationsService';
import type {
  ComplaintCategory,
  ComplaintPriority,
  ComplaintResponse,
  ComplaintStatus,
} from '../types/api';

const COMPLAINT_CATEGORIES: ComplaintCategory[] = [
  'ELECTRICAL',
  'PLUMBING',
  'WIFI_INTERNET',
  'FOOD_MESS',
  'HOUSEKEEPING',
  'SECURITY',
  'OTHER',
];

const COMPLAINT_PRIORITIES: ComplaintPriority[] = [
  'LOW',
  'MEDIUM',
  'HIGH',
  'URGENT',
];

const COMPLAINT_STATUSES: ComplaintStatus[] = [
  'OPEN',
  'IN_PROGRESS',
  'RESOLVED',
  'CLOSED',
];

export function ComplaintsPage() {
  const { isStaff } = useAuth();
  const { showSuccess, showError } = useToast();

  const [complaints, setComplaints] = useState<ComplaintResponse[]>([]);
  const [statusFilter, setStatusFilter] = useState<ComplaintStatus | ''>('');
  const [isLoading, setIsLoading] = useState(true);

  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [editingComplaint, setEditingComplaint] =
    useState<ComplaintResponse | null>(null);

  // Create complaint form
  const [category, setCategory] = useState<ComplaintCategory>('ELECTRICAL');
  const [priority, setPriority] = useState<ComplaintPriority>('MEDIUM');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Update complaint form
  const [newStatus, setNewStatus] = useState<ComplaintStatus>('IN_PROGRESS');
  const [adminRemarks, setAdminRemarks] = useState('');
  const [isUpdating, setIsUpdating] = useState(false);

  const loadComplaints = useCallback(async () => {
    setIsLoading(true);
    try {
      const list = isStaff
        ? await operationsService.getComplaints(statusFilter || undefined)
        : await operationsService.getMyComplaints();
      setComplaints(list);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load complaints.'));
    } finally {
      setIsLoading(false);
    }
  }, [isStaff, statusFilter, showError]);

  useEffect(() => {
    loadComplaints();
  }, [loadComplaints]);

  const handleCreateComplaint = async (event: FormEvent) => {
    event.preventDefault();
    setIsSubmitting(true);
    try {
      const created = await operationsService.createComplaint({
        category,
        priority,
        title: title.trim(),
        description: description.trim(),
      });
      showSuccess(`Ticket ${created.ticketNumber} submitted.`);
      setIsCreateOpen(false);
      setTitle('');
      setDescription('');
      await loadComplaints();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to submit complaint.'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const openUpdateModal = (complaint: ComplaintResponse) => {
    setEditingComplaint(complaint);
    setNewStatus(complaint.status);
    setAdminRemarks(complaint.adminRemarks || '');
  };

  const handleUpdateComplaint = async (event: FormEvent) => {
    event.preventDefault();
    if (!editingComplaint) return;

    setIsUpdating(true);
    try {
      await operationsService.updateComplaintStatus(editingComplaint.id, {
        status: newStatus,
        adminRemarks: adminRemarks.trim() || undefined,
      });
      showSuccess(`Ticket ${editingComplaint.ticketNumber} updated.`);
      setEditingComplaint(null);
      await loadComplaints();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to update ticket.'));
    } finally {
      setIsUpdating(false);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading complaints..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            {isStaff ? 'Resident Complaints' : 'My Complaints'}
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            {isStaff
              ? 'Review maintenance tickets, update status, and add resolution remarks'
              : 'Raise maintenance requests and track resolution updates'}
          </p>
        </div>

        <div className="flex items-center gap-3">
          {isStaff && (
            <select
              value={statusFilter}
              onChange={(e) =>
                setStatusFilter(e.target.value as ComplaintStatus | '')
              }
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
            >
              <option value="">All Statuses</option>
              {COMPLAINT_STATUSES.map((st) => (
                <option key={st} value={st}>
                  {formatEnumLabel(st)}
                </option>
              ))}
            </select>
          )}

          {!isStaff && (
            <button
              type="button"
              onClick={() => setIsCreateOpen(true)}
              className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
            >
              <MessageSquarePlus className="h-4 w-4" />
              Raise Ticket
            </button>
          )}
        </div>
      </div>

      {complaints.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <Wrench className="mx-auto h-10 w-10 text-slate-400" />
          <p className="mt-3 text-base font-semibold text-slate-900">
            No complaints found
          </p>
          <p className="mt-1 text-sm text-slate-500">
            {isStaff
              ? 'No tickets match the selected filter.'
              : 'Everything looks good! Raise a ticket if you need assistance.'}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4">
          {complaints.map((complaint) => (
            <article
              key={complaint.id}
              className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-bold text-indigo-600">
                      {complaint.ticketNumber}
                    </span>
                    <StatusBadge status={complaint.status} />
                    <StatusBadge status={complaint.priority} />
                    <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600">
                      {formatEnumLabel(complaint.category)}
                    </span>
                  </div>
                  <h2 className="mt-2 text-base font-bold text-slate-900">
                    {complaint.title}
                  </h2>
                </div>

                {isStaff && (
                  <button
                    type="button"
                    onClick={() => openUpdateModal(complaint)}
                    className="rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                  >
                    Update Status
                  </button>
                )}
              </div>

              <p className="mt-2 text-sm text-slate-600">
                {complaint.description}
              </p>

              {complaint.adminRemarks && (
                <div className="mt-3 rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs text-slate-700">
                  <span className="font-semibold text-slate-900">
                    Staff Remarks:{' '}
                  </span>
                  {complaint.adminRemarks}
                </div>
              )}

              <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3 text-xs text-slate-500">
                <span>
                  {complaint.tenantName}
                  {complaint.propertyName
                    ? ` • ${complaint.propertyName} (Room ${complaint.roomNumber})`
                    : ''}
                </span>
                <span>Created {formatDateTime(complaint.createdAt)}</span>
              </div>
            </article>
          ))}
        </div>
      )}

      <Modal
        isOpen={isCreateOpen}
        onClose={() => setIsCreateOpen(false)}
        title="Raise Support Ticket"
        subtitle="Describe the issue and our staff will resolve it promptly"
      >
        <form onSubmit={handleCreateComplaint} className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Category
              </label>
              <select
                value={category}
                onChange={(e) =>
                  setCategory(e.target.value as ComplaintCategory)
                }
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                {COMPLAINT_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {formatEnumLabel(cat)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Priority
              </label>
              <select
                value={priority}
                onChange={(e) =>
                  setPriority(e.target.value as ComplaintPriority)
                }
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                {COMPLAINT_PRIORITIES.map((pri) => (
                  <option key={pri} value={pri}>
                    {formatEnumLabel(pri)}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Title
            </label>
            <input
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="AC not cooling in Room 101"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Description
            </label>
            <textarea
              required
              rows={4}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Provide details about the issue..."
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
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
              {isSubmitting ? 'Submitting...' : 'Submit Ticket'}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(editingComplaint)}
        onClose={() => setEditingComplaint(null)}
        title="Update Complaint Status"
        subtitle={editingComplaint?.ticketNumber}
      >
        <form onSubmit={handleUpdateComplaint} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700">
              Status
            </label>
            <select
              value={newStatus}
              onChange={(e) =>
                setNewStatus(e.target.value as ComplaintStatus)
              }
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              {COMPLAINT_STATUSES.map((st) => (
                <option key={st} value={st}>
                  {formatEnumLabel(st)}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Admin Remarks
            </label>
            <textarea
              rows={3}
              value={adminRemarks}
              onChange={(e) => setAdminRemarks(e.target.value)}
              placeholder="Technician assigned / issue resolved..."
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="flex justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={() => setEditingComplaint(null)}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isUpdating}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
            >
              {isUpdating ? 'Updating...' : 'Save Update'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
