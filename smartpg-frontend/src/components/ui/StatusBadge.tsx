import { formatEnumLabel } from '../../lib/formatters';

interface StatusBadgeProps {
  status: string;
  className?: string;
}

const STATUS_STYLE_MAP: Record<string, string> = {
  AVAILABLE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PAID: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  VERIFIED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  RESOLVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REFUNDED: 'bg-emerald-50 text-emerald-700 border-emerald-200',

  OCCUPIED: 'bg-rose-50 text-rose-700 border-rose-200',
  OVERDUE: 'bg-rose-50 text-rose-700 border-rose-200',
  REJECTED: 'bg-rose-50 text-rose-700 border-rose-200',
  URGENT: 'bg-rose-50 text-rose-700 border-rose-200',
  HIGH: 'bg-rose-50 text-rose-700 border-rose-200',

  PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  PARTIAL: 'bg-amber-50 text-amber-700 border-amber-200',
  IN_PROGRESS: 'bg-amber-50 text-amber-700 border-amber-200',
  RESERVED: 'bg-amber-50 text-amber-700 border-amber-200',
  MEDIUM: 'bg-amber-50 text-amber-700 border-amber-200',
  NOTICE_PERIOD: 'bg-amber-50 text-amber-700 border-amber-200',
  PENDING_REFUND: 'bg-amber-50 text-amber-700 border-amber-200',

  OPEN: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  MAINTENANCE: 'bg-slate-100 text-slate-700 border-slate-300',
  CLOSED: 'bg-slate-100 text-slate-600 border-slate-200',
  LOW: 'bg-slate-100 text-slate-600 border-slate-200',
  NO_REFUND_DUE: 'bg-slate-100 text-slate-600 border-slate-200',
};

export function StatusBadge({ status, className = '' }: StatusBadgeProps) {
  const normalized = status.toUpperCase();
  const badgeStyle =
    STATUS_STYLE_MAP[normalized] ||
    'bg-slate-100 text-slate-700 border-slate-200';

  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${badgeStyle} ${className}`}
    >
      {formatEnumLabel(status)}
    </span>
  );
}
