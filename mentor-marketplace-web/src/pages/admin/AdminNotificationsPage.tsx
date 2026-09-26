import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  fetchAdminNotifications,
  formatAdminDate,
  type AdminNotificationItem,
} from "@/features/admin";

export function AdminNotificationsPage() {
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminNotificationItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminNotifications({ page, pageSize });
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setRows(res.data.items);
    setTotal(res.data.total);
    setTotalPages(res.data.totalPages);
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminNotificationItem>[] = [
    {
      key: "template",
      header: "Template",
      sticky: true,
      render: (r) => r.template || r.id,
    },
    { key: "channel", header: "Channel", render: (r) => r.channel || "—" },
    {
      key: "recipient",
      header: "Recipient",
      render: (r) => r.recipient || "—",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "sent",
      header: "Sent",
      render: (r) => formatAdminDate(r.sentAt),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Notifications</h1>
        <p className="text-sm text-zinc-500">Outbound notification delivery log.</p>
      </div>
      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {unavailable && !loading ? (
        <AdminEmptyState
          title="Notifications API not yet available"
          description="GET /admin/notifications will populate this log when live."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No notifications" />}
          />
          <AdminPagination
            page={page}
            totalPages={totalPages}
            total={total}
            pageSize={pageSize}
            onPageChange={setPage}
          />
        </>
      )}
    </div>
  );
}
