import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Download } from "lucide-react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminFilterBar } from "@/components/admin/AdminFilterBar";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  downloadCsv,
  fetchAdminMentors,
  formatAdminDate,
  formatAdminMoney,
  rowsToCsv,
  type AdminMentorListItem,
} from "@/features/admin";

export function AdminMentorsPage() {
  const navigate = useNavigate();
  const [filters, setFilters] = useState({ q: "", status: "" });
  const [applied, setApplied] = useState({ q: "", status: "" });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminMentorListItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminMentors({
      page,
      pageSize,
      q: applied.q || undefined,
      status: applied.status || undefined,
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

  const columns: AdminColumn<AdminMentorListItem>[] = [
    {
      key: "name",
      header: "Mentor",
      sticky: true,
      render: (r) => (
        <Link
          to={`/admin/mentors/${r.id}`}
          className="font-medium text-zinc-900 hover:underline"
          onClick={(e) => e.stopPropagation()}
        >
          {r.name || r.email || r.id}
        </Link>
      ),
    },
    {
      key: "email",
      header: "Email",
      render: (r) => <span className="text-zinc-600">{r.email || "—"}</span>,
    },
    {
      key: "phone",
      header: "Phone",
      render: (r) => r.phone || "—",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "verification",
      header: "Verification",
      render: (r) => <AdminStatusBadge status={r.verificationStatus} />,
    },
    {
      key: "rate",
      header: "Rate",
      render: (r) => formatAdminMoney(r.hourlyRate) ?? "—",
    },
    {
      key: "created",
      header: "Created",
      render: (r) => formatAdminDate(r.createdAt),
    },
  ];

  function exportCsv() {
    const csv = rowsToCsv(
      rows as Record<string, unknown>[],
      [
        { key: "id", label: "id" },
        { key: "name", label: "name" },
        { key: "email", label: "email" },
        { key: "phone", label: "phone" },
        { key: "status", label: "status" },
        { key: "verificationStatus", label: "verification" },
        { key: "hourlyRate", label: "hourlyRate" },
        { key: "createdAt", label: "createdAt" },
      ]
    );
    downloadCsv(`mentors-page-${page}.csv`, csv);
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-zinc-900">Mentors</h1>
          <p className="text-sm text-zinc-500">Search, filter, and review mentor accounts.</p>
        </div>
      </div>

      <AdminFilterBar
        fields={[
          { key: "q", label: "Search", placeholder: "Name or email" },
          {
            key: "status",
            label: "Status",
            type: "select",
            options: [
              { value: "ACTIVE", label: "Active" },
              { value: "SUSPENDED", label: "Suspended" },
              { value: "PENDING", label: "Pending" },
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
          setFilters({ q: "", status: "" });
          setApplied({ q: "", status: "" });
          setPage(1);
        }}
        actions={
          <button
            type="button"
            onClick={exportCsv}
            disabled={rows.length === 0}
            className="inline-flex h-9 items-center gap-1.5 rounded-md border border-zinc-200 bg-white px-3 text-sm font-medium text-zinc-700 hover:bg-zinc-50 disabled:opacity-40"
            title="Exports current page only"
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

      {unavailable && !loading && (
        <AdminEmptyState
          title="Mentors API not yet available"
          description="GET /admin/mentors will populate this table when the backend ships."
        />
      )}

      {!unavailable && (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={
              <AdminEmptyState title="No mentors found" description="Try adjusting filters." />
            }
            onRowClick={(r) => navigate(`/admin/mentors/${r.id}`)}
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
