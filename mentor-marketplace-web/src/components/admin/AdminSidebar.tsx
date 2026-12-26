import type { ComponentType } from "react";
import { NavLink } from "react-router-dom";
import {
  AlertTriangle,
  Calendar,
  ClipboardCheck,
  CreditCard,
  FileWarning,
  LayoutDashboard,
  Library,
  Package,
  Settings,
  ShieldCheck,
  Tags,
  Users,
  UserRound,
  BookOpen,
  Bell,
  ScrollText,
  BadgeIndianRupee,
} from "lucide-react";

type NavItem = {
  to: string;
  label: string;
  icon: ComponentType<{ className?: string }>;
  end?: boolean;
};

type NavGroup = { title: string; items: NavItem[] };

const GROUPS: NavGroup[] = [
  {
    title: "Operations",
    items: [
      { to: "/admin/overview", label: "Overview", icon: LayoutDashboard, end: true },
      { to: "/admin/mentors", label: "Mentors", icon: Users },
      { to: "/admin/mentees", label: "Mentees", icon: UserRound },
      { to: "/admin/bookings", label: "Bookings & Sessions", icon: BookOpen },
    ],
  },
  {
    title: "Learning",
    items: [{ to: "/admin/question-bank", label: "Question Bank", icon: Library }],
  },
  {
    title: "Finance",
    items: [
      { to: "/admin/finance", label: "Earnings", icon: BadgeIndianRupee },
      { to: "/admin/packages", label: "Packages", icon: Package },
      { to: "/admin/pricing", label: "Pricing", icon: CreditCard },
    ],
  },
  {
    title: "Trust & Safety",
    items: [
      { to: "/admin/verification", label: "Verification", icon: ShieldCheck },
      { to: "/admin/assessments", label: "Assessments", icon: ClipboardCheck },
      { to: "/admin/reports", label: "Reports", icon: FileWarning },
    ],
  },
  {
    title: "System",
    items: [
      { to: "/admin/calendar", label: "Calendar", icon: Calendar },
      { to: "/admin/notifications", label: "Notifications", icon: Bell },
      { to: "/admin/audit-log", label: "Audit Log", icon: ScrollText },
      { to: "/admin/categories", label: "Categories", icon: Tags },
      { to: "/admin/settings", label: "Settings", icon: Settings },
    ],
  },
];

const linkClass = ({ isActive }: { isActive: boolean }) =>
  [
    "flex items-center gap-2.5 rounded-md px-2.5 py-2 text-sm transition-colors",
    isActive
      ? "bg-zinc-800 text-[var(--admin-sidebar-active)] font-medium"
      : "text-[var(--admin-sidebar-text)] hover:bg-zinc-800/60 hover:text-zinc-100",
  ].join(" ");

export function AdminSidebar({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <aside className="flex h-full w-60 shrink-0 flex-col bg-[var(--admin-sidebar)] text-zinc-100">
      <div className="border-b border-zinc-800 px-4 py-4">
        <p className="text-xs font-semibold uppercase tracking-wider text-zinc-500">
          MentiMentor
        </p>
        <p className="mt-0.5 text-sm font-semibold text-zinc-100">Admin</p>
      </div>
      <nav className="flex-1 overflow-y-auto px-2 py-3">
        {GROUPS.map((group) => (
          <div key={group.title} className="mb-4">
            <p className="mb-1.5 px-2.5 text-[10px] font-semibold uppercase tracking-wider text-zinc-600">
              {group.title}
            </p>
            <ul className="space-y-0.5">
              {group.items.map((item) => {
                const Icon = item.icon;
                return (
                  <li key={item.to}>
                    <NavLink
                      to={item.to}
                      end={item.end}
                      className={linkClass}
                      onClick={onNavigate}
                    >
                      <Icon className="h-4 w-4 shrink-0 opacity-80" />
                      <span className="truncate">{item.label}</span>
                    </NavLink>
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>
      <div className="border-t border-zinc-800 px-4 py-3 text-[11px] text-zinc-600">
        <span className="inline-flex items-center gap-1">
          <AlertTriangle className="h-3 w-3" />
          Internal use only
        </span>
      </div>
    </aside>
  );
}
