import { useCallback, useEffect, useState } from "react";
import { Download } from "lucide-react";
import { AdminConfirmDialog } from "@/components/admin/AdminConfirmDialog";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminFilterBar } from "@/components/admin/AdminFilterBar";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import { normalizeApiError } from "@/lib/apiError";
import {
  downloadCsv,
  fetchAdminReports,
  formatAdminDate,
  patchAdminReport,
  rowsToCsv,
  type AdminReportItem,
} from "@/features/admin";

export function AdminReportsPage() {
  const [filters, setFilters] = useState({ status: "NEW", q: "" });
  const [applied, setApplied] = useState({ status: "NEW", q: "" });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminReportItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [selected, setSelected] = useState<AdminReportItem | null>(null);
  const [action, setAction] = useState<"resolve" | "dismiss" | null>(null);
  const [busy, setBusy] = useState(false);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminReports({
      page,
      pageSize,
      status: applied.status || undefined,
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

  async function applyAction(note?: string) {
    if (!selected || !action) return;
    setBusy(true);
    try {
      await patchAdminReport(selected.id, {
        status: action === "resolve" ? "RESOLVED" : "DISMISSED",
        resolution: note,
        note,
      });
      setAction(null);
      setSelected(null);
      await load();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setBusy(false);
    }
  }

  const columns: AdminColumn<AdminReportItem>[] = [
    {
      key: "id",
      header: "Report",
      sticky: true,
      render: (r) => <span className="font-mono text-xs">{r.id.slice(0, 8)}…</span>,
    },
    {
      key: "reason",
      header: "Reason",
      render: (r) => r.reason || "—",
    },
    {
      key: "subject",
      header: "Subject",
      render: (r) =>
        `${r.subjectType || "—"}: ${r.subjectName || r.subjectId || "—"}`,
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "created",
      header: "Created",
      render: (r) => formatAdminDate(r.createdAt),
    },
    {
      key: "actions",
      header: "",
      render: (r) => (
        <div className="flex gap-1">
          <button
            type="button"
            className="rounded border border-zinc-200 px-2 py-0.5 text-xs font-medium"
            onClick={(e) => {
              e.stopPropagation();
              setSelected(r);
              setAction("resolve");
            }}
          >
            Resolve
          </button>
          <button
            type="button"
            className="rounded border border-zinc-200 px-2 py-0.5 text-xs font-medium"
            onClick={(e) => {
              e.stopPropagation();
              setSelected(r);
              setAction("dismiss");
            }}
          >
            Dismiss
          </button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Reports</h1>
        <p className="text-sm text-zinc-500">Trust & safety queue for user-submitted reports.</p>
      </div>

      <AdminFilterBar
        fields={[
          { key: "q", label: "Search", placeholder: "Reason or subject" },
          {
            key: "status",
            label: "Status",
            type: "select",
            options: [
              { value: "NEW", label: "New" },
              { value: "INVESTIGATING", label: "Investigating" },
              { value: "ACTION_REQUIRED", label: "Action required" },
              { value: "RESOLVED", label: "Resolved" },
              { value: "DISMISSED", label: "Dismissed" },
            ],
          },
        ]}
        values={filters}
        onChange={(k, v) => setFilters((f) => ({ ...f, [k]: v }))}
        onSubmit={() => {
          setPage(1);
          setApplied(filters);
        }}
        onReset={() => {
          setFilters({ status: "", q: "" });
          setApplied({ status: "", q: "" });
          setPage(1);
        }}
        actions={
          <button
            type="button"
            onClick={() =>
              downloadCsv(
                `reports-page-${page}.csv`,
                rowsToCsv(rows as Record<string, unknown>[], [
                  { key: "id", label: "id" },
                  { key: "reason", label: "reason" },
                  { key: "status", label: "status" },
                  { key: "subjectType", label: "subjectType" },
                  { key: "createdAt", label: "createdAt" },
                ])
              )
            }
            disabled={rows.length === 0}
            className="inline-flex h-9 items-center gap-1.5 rounded-md border border-zinc-200 bg-white px-3 text-sm font-medium disabled:opacity-40"
          >
            <Download className="h-4 w-4" />
            CSV
          </button>
        }
      />

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Reports API not yet available"
          description="GET /admin/reports will populate this queue when the backend ships."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No reports" />}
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

      <AdminConfirmDialog
        open={!!action && !!selected}
        title={action === "resolve" ? "Resolve report" : "Dismiss report"}
        message="Add an optional note for the audit trail."
        confirmLabel={action === "resolve" ? "Resolve" : "Dismiss"}
        requireReason
        busy={busy}
        onClose={() => {
          setAction(null);
          setSelected(null);
        }}
        onConfirm={(note) => void applyAction(note)}
      />
    </div>
  );
}
