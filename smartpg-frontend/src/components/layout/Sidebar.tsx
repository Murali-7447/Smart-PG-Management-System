import { NavLink } from 'react-router-dom';
import {
  Building2,
  CreditCard,
  LayoutDashboard,
  Megaphone,
  MessageSquareWarning,
  ShieldCheck,
  Users,
  UtensilsCrossed,
  X,
  type LucideIcon,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';

interface NavigationItem {
  label: string;
  to: string;
  icon: LucideIcon;
}

const STAFF_NAVIGATION_ITEMS: NavigationItem[] = [
  { label: 'Dashboard', to: '/dashboard', icon: LayoutDashboard },
  { label: 'Properties & Beds', to: '/properties', icon: Building2 },
  { label: 'Tenants & Allocations', to: '/tenants', icon: Users },
  { label: 'Billing & Payments', to: '/billing', icon: CreditCard },
  { label: 'Mess & Food', to: '/mess', icon: UtensilsCrossed },
  { label: 'Complaints', to: '/complaints', icon: MessageSquareWarning },
  { label: 'Notices', to: '/notices', icon: Megaphone },
];

const ADMIN_ONLY_NAVIGATION_ITEMS: NavigationItem[] = [
  { label: 'Staff / Wardens', to: '/staff/wardens', icon: ShieldCheck },
];

const TENANT_NAVIGATION_ITEMS: NavigationItem[] = [
  { label: 'My Dashboard', to: '/dashboard', icon: LayoutDashboard },
  { label: 'My Invoices & Payments', to: '/billing', icon: CreditCard },
  { label: 'Mess & Food', to: '/mess', icon: UtensilsCrossed },
  { label: 'My Complaints', to: '/complaints', icon: MessageSquareWarning },
  { label: 'Notice Board', to: '/notices', icon: Megaphone },
];

interface SidebarProps {
  isOpen: boolean;
  onClose: () => void;
}

export function Sidebar({ isOpen, onClose }: SidebarProps) {
  const { isStaff, isAdmin } = useAuth();
  const navigationItems = isStaff
    ? [
        ...STAFF_NAVIGATION_ITEMS,
        ...(isAdmin ? ADMIN_ONLY_NAVIGATION_ITEMS : []),
      ]
    : TENANT_NAVIGATION_ITEMS;

  return (
    <>
      {isOpen && (
        <div
          className="fixed inset-0 z-30 bg-slate-900/40 lg:hidden"
          onClick={onClose}
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r border-slate-200 bg-white transition-transform duration-200 lg:static lg:translate-x-0 ${
          isOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex h-16 items-center justify-between border-b border-slate-200 px-6">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-600 font-bold text-white shadow-sm">
              SP
            </div>
            <div>
              <span className="text-base font-bold tracking-tight text-slate-900">
                SmartPG
              </span>
              <span className="block text-[11px] font-medium text-slate-400">
                PG & Hostel Suite
              </span>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 lg:hidden"
            aria-label="Close navigation"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <nav className="flex-1 space-y-1 p-4">
          {navigationItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={onClose}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-indigo-50 text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`
                }
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span>{item.label}</span>
              </NavLink>
            );
          })}
        </nav>

        <div className="border-t border-slate-200 p-4 text-xs text-slate-400">
          SmartPG Portal v1.0
        </div>
      </aside>
    </>
  );
}
