import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  fetchAdminCalendar,
  formatAdminDate,
  type AdminCalendarEvent,
} from "@/features/admin";

export function AdminCalendarPage() {
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminCalendarEvent[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminCalendar({ pageSize: 50 });
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setRows(res.data.items);
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminCalendarEvent>[] = [
    {
      key: "title",
      header: "Event",
      sticky: true,
      render: (r) => r.title || r.id,
    },
    { key: "mentor", header: "Mentor", render: (r) => r.mentorName || "—" },
    { key: "mentee", header: "Mentee", render: (r) => r.menteeName || "—" },
    {
      key: "starts",
      header: "Starts",
      render: (r) => formatAdminDate(r.startsAt),
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Calendar</h1>
        <p className="text-sm text-zinc-500">Upcoming sessions across the platform.</p>
      </div>
      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {unavailable && !loading ? (
        <AdminEmptyState
          title="Calendar API not yet available"
          description="GET /admin/calendar will populate upcoming sessions when live."
        />
      ) : (
        <AdminDataTable
          columns={columns}
          rows={rows}
          loading={loading}
          empty={<AdminEmptyState title="No upcoming events" />}
        />
      )}
    </div>
  );
}
