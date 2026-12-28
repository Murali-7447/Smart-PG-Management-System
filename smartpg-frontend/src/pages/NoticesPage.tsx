import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Megaphone, Plus, Trash2 } from 'lucide-react';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { extractApiErrorMessage } from '../lib/errorHandler';
import { formatDateTime } from '../lib/formatters';
import { operationsService } from '../services/operationsService';
import { propertyService } from '../services/propertyService';
import type { NoticeResponse, PropertyResponse } from '../types/api';

const NOTICE_TYPES = ['GENERAL', 'MAINTENANCE', 'RENT_REMINDER', 'URGENT'];

export function NoticesPage() {
  const { isStaff } = useAuth();
  const { showSuccess, showError } = useToast();

  const [notices, setNotices] = useState<NoticeResponse[]>([]);
  const [properties, setProperties] = useState<PropertyResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isCreateOpen, setIsCreateOpen] = useState(false);

  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [noticeType, setNoticeType] = useState('GENERAL');
  const [propertyId, setPropertyId] = useState<string>('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const loadNotices = useCallback(async () => {
    setIsLoading(true);
    try {
      const [noticeList, propertyList] = await Promise.all([
        operationsService.getNotices(),
        isStaff
          ? propertyService.getProperties().catch(() => [])
          : Promise.resolve([]),
      ]);
      setNotices(noticeList);
      setProperties(propertyList);
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to load notices.'));
    } finally {
      setIsLoading(false);
    }
  }, [isStaff, showError]);

  useEffect(() => {
    loadNotices();
  }, [loadNotices]);

  const handleCreateNotice = async (event: FormEvent) => {
    event.preventDefault();
    setIsSubmitting(true);
    try {
      await operationsService.createNotice({
        title: title.trim(),
        content: content.trim(),
        noticeType,
        propertyId: propertyId ? Number(propertyId) : null,
      });
      showSuccess('Notice published successfully.');
      setIsCreateOpen(false);
      setTitle('');
      setContent('');
      setPropertyId('');
      await loadNotices();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to publish notice.'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleArchiveNotice = async (noticeId: number) => {
    try {
      await operationsService.archiveNotice(noticeId);
      showSuccess('Notice archived.');
      await loadNotices();
    } catch (error) {
      showError(extractApiErrorMessage(error, 'Failed to archive notice.'));
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading notice board..." />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Notice Board
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Community announcements, maintenance schedules, and important reminders
          </p>
        </div>

        {isStaff && (
          <button
            type="button"
            onClick={() => setIsCreateOpen(true)}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            Post Notice
          </button>
        )}
      </div>

      {notices.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-12 text-center">
          <Megaphone className="mx-auto h-10 w-10 text-slate-400" />
          <p className="mt-3 text-base font-semibold text-slate-900">
            No active notices
          </p>
          <p className="mt-1 text-sm text-slate-500">
            Announcements posted by management will appear here.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {notices.map((notice) => (
            <article
              key={notice.id}
              className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-semibold text-indigo-700">
                      {notice.noticeType}
                    </span>
                    <span className="text-xs font-medium text-slate-500">
                      {notice.propertyName || 'All Properties'}
                    </span>
                  </div>
                  {isStaff && (
                    <button
                      type="button"
                      onClick={() => handleArchiveNotice(notice.id)}
                      className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                      title="Archive notice"
                      aria-label="Archive notice"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                </div>

                <h2 className="mt-3 text-base font-bold text-slate-900">
                  {notice.title}
                </h2>
                <p className="mt-1.5 whitespace-pre-line text-sm text-slate-600">
                  {notice.content}
                </p>
              </div>

              <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs text-slate-400">
                <span>Posted by {notice.postedByName}</span>
                <span>{formatDateTime(notice.createdAt)}</span>
              </div>
            </article>
          ))}
        </div>
      )}

      <Modal
        isOpen={isCreateOpen}
        onClose={() => setIsCreateOpen(false)}
        title="Publish Notice"
        subtitle="Post an announcement for residents"
      >
        <form onSubmit={handleCreateNotice} className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">
                Notice Type
              </label>
              <select
                value={noticeType}
                onChange={(e) => setNoticeType(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                {NOTICE_TYPES.map((type) => (
                  <option key={type} value={type}>
                    {type}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">
                Target Property
              </label>
              <select
                value={propertyId}
                onChange={(e) => setPropertyId(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
              >
                <option value="">All Properties</option>
                {properties.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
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
              placeholder="Water Tank Cleaning Schedule"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Content
            </label>
            <textarea
              required
              rows={4}
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="Write the announcement details..."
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
              {isSubmitting ? 'Publishing...' : 'Publish Notice'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
