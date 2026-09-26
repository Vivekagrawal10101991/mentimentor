import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminFilterBar } from "@/components/admin/AdminFilterBar";
import { AdminPagination } from "@/components/admin/AdminPagination";
import {
  fetchAdminAuditLog,
  formatAdminDate,
  type AdminAuditLogItem,
} from "@/features/admin";

export function AdminAuditLogPage() {
  const [filters, setFilters] = useState({ q: "" });
  const [applied, setApplied] = useState({ q: "" });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminAuditLogItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminAuditLog({
      page,
      pageSize,
      q: applied.q || undefined,
    });
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setRows(res.data.items);
    setTotal(res.data.total);
    setTotalPages(res.data.totalPages);
  }, [page, applied]);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminAuditLogItem>[] = [
    {
      key: "at",
      header: "When",
      sticky: true,
      render: (r) => formatAdminDate(r.createdAt),
    },
    { key: "actor", header: "Actor", render: (r) => r.actor || "—" },
    { key: "action", header: "Action", render: (r) => r.action || "—" },
    {
      key: "target",
      header: "Target",
      render: (r) =>
        r.targetType
          ? `${r.targetType}${r.targetId ? ` · ${r.targetId}` : ""}`
          : "—",
    },
    {
      key: "detail",
      header: "Detail",
      render: (r) => (
        <span className="max-w-xs truncate block text-zinc-600">
          {r.detail || "—"}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Audit Log</h1>
        <p className="text-sm text-zinc-500">Staff actions and sensitive mutations.</p>
      </div>

      <AdminFilterBar
        fields={[{ key: "q", label: "Search", placeholder: "Actor or action" }]}
        values={filters}
        onChange={(k, v) => setFilters((f) => ({ ...f, [k]: v }))}
        onSubmit={() => {
          setPage(1);
          setApplied(filters);
        }}
        onReset={() => {
          setFilters({ q: "" });
          setApplied({ q: "" });
          setPage(1);
        }}
      />

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Audit log not yet available"
          description="GET /admin/audit-log will populate this table when live."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No audit events" />}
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
