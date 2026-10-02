import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Bell } from "lucide-react";
import { endpoints, httpClient } from "@/services/api";

export type InAppNotificationItem = {
  id: string;
  eventType: string;
  title: string;
  message: string;
  relatedEntityType: string;
  relatedEntityId: string | null;
  actionPath: string | null;
  unread: boolean;
  createdAt: string;
  readAt: string | null;
};

type ListResponse = {
  data: InAppNotificationItem[];
  unreadCount: number;
};

function formatWhen(iso: string): string {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  const now = new Date();
  const sameDay =
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate();
  const time = d.toLocaleTimeString(undefined, {
    hour: "numeric",
    minute: "2-digit",
  });
  if (sameDay) return `Today · ${time}`;
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  const isYesterday =
    d.getFullYear() === yesterday.getFullYear() &&
    d.getMonth() === yesterday.getMonth() &&
    d.getDate() === yesterday.getDate();
  if (isYesterday) return `Yesterday · ${time}`;
  return (
    d.toLocaleDateString(undefined, { month: "short", day: "numeric" }) +
    ` · ${time}`
  );
}

function resolvePath(item: InAppNotificationItem): string {
  if (item.actionPath && item.actionPath.startsWith("/")) {
    return item.actionPath;
  }
  if (item.relatedEntityType === "BOOKING" && item.relatedEntityId) {
    return `/bookings/${item.relatedEntityId}/session`;
  }
  return "/dashboard";
}

export function NotificationBell({ className = "" }: { className?: string }) {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [items, setItems] = useState<InAppNotificationItem[]>([]);
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(false);
  const panelRef = useRef<HTMLDivElement>(null);

  const refresh = useCallback(async () => {
    try {
      const { data } = await httpClient.get<ListResponse>(endpoints.notifications, {
        params: { page: 0, pageSize: 20 },
      });
      setItems(Array.isArray(data.data) ? data.data : []);
      setUnread(typeof data.unreadCount === "number" ? data.unreadCount : 0);
    } catch {
      // Silent — bell is non-critical chrome
    }
  }, []);

  useEffect(() => {
    void refresh();
    const id = window.setInterval(() => void refresh(), 60_000);
    return () => window.clearInterval(id);
  }, [refresh]);

  useEffect(() => {
    if (!open) return;
    function onDoc(e: MouseEvent) {
      if (panelRef.current && !panelRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, [open]);

  async function openPanel() {
    setOpen((v) => !v);
    if (!open) {
      setLoading(true);
      await refresh();
      setLoading(false);
    }
  }

  async function markRead(item: InAppNotificationItem) {
    if (item.unread) {
      try {
        await httpClient.post(endpoints.notificationRead(item.id));
        setItems((prev) =>
          prev.map((n) =>
            n.id === item.id
              ? { ...n, unread: false, readAt: new Date().toISOString() }
              : n
          )
        );
        setUnread((c) => Math.max(0, c - 1));
      } catch {
        // ignore
      }
    }
    setOpen(false);
    navigate(resolvePath(item));
  }

  async function markAll() {
    try {
      const { data } = await httpClient.post<{ unreadCount: number }>(
        endpoints.notificationsReadAll
      );
      setUnread(typeof data.unreadCount === "number" ? data.unreadCount : 0);
      setItems((prev) =>
        prev.map((n) => ({
          ...n,
          unread: false,
          readAt: n.readAt ?? new Date().toISOString(),
        }))
      );
    } catch {
      // ignore
    }
  }

  return (
    <div className={`relative ${className}`} ref={panelRef}>
      <button
        type="button"
        onClick={() => void openPanel()}
        className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl text-slate-600 transition hover:bg-slate-100/80 hover:text-slate-900 focus:outline-none focus-visible:ring-2 focus-visible:ring-primary-500/35"
        aria-label={
          unread > 0 ? `Notifications, ${unread} unread` : "Notifications"
        }
        aria-expanded={open}
      >
        <Bell className="h-5 w-5" strokeWidth={2} />
        {unread > 0 ? (
          <span className="absolute right-1 top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#101A5C] px-1 text-[10px] font-bold text-[#DFFF2F]">
            {unread > 9 ? "9+" : unread}
          </span>
        ) : null}
      </button>

      {open ? (
        <div className="absolute right-0 z-50 mt-2 w-[min(100vw-2rem,22rem)] overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xl shadow-slate-900/10">
          <div className="flex items-center justify-between border-b border-slate-100 px-4 py-3">
            <p className="text-sm font-bold text-[#101A5C]">Notifications</p>
            {unread > 0 ? (
              <button
                type="button"
                onClick={() => void markAll()}
                className="text-xs font-semibold text-[#243B8F] hover:underline"
              >
                Mark all read
              </button>
            ) : null}
          </div>
          <div className="max-h-80 overflow-y-auto">
            {loading ? (
              <p className="px-4 py-8 text-center text-sm text-slate-500">
                Loading…
              </p>
            ) : items.length === 0 ? (
              <p className="px-4 py-8 text-center text-sm text-slate-500">
                You're all caught up.
              </p>
            ) : (
              <ul>
                {items.map((item) => (
                  <li key={item.id}>
                    <button
                      type="button"
                      onClick={() => void markRead(item)}
                      className={`flex w-full flex-col gap-0.5 px-4 py-3 text-left transition hover:bg-slate-50 ${
                        item.unread ? "bg-[#F6F7F2]" : "bg-white"
                      }`}
                    >
                      <span
                        className={`text-sm leading-snug ${
                          item.unread
                            ? "font-semibold text-[#101A5C]"
                            : "font-medium text-slate-700"
                        }`}
                      >
                        {item.title}
                      </span>
                      <span className="line-clamp-2 text-xs text-slate-500">
                        {item.message}
                      </span>
                      <span className="text-[11px] text-slate-400">
                        {formatWhen(item.createdAt)}
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      ) : null}
    </div>
  );
}
