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
  fetchAdminMentees,
  formatAdminDate,
  rowsToCsv,
  type AdminMenteeListItem,
} from "@/features/admin";

export function AdminMenteesPage() {
  const navigate = useNavigate();
  const [filters, setFilters] = useState({ q: "", status: "" });
  const [applied, setApplied] = useState({ q: "", status: "" });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminMenteeListItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminMentees({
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

  const columns: AdminColumn<AdminMenteeListItem>[] = [
    {
      key: "name",
      header: "Mentee",
      sticky: true,
      render: (r) => (
        <Link
          to={`/admin/mentees/${r.id}`}
          className="font-medium text-zinc-900 hover:underline"
          onClick={(e) => e.stopPropagation()}
        >
          {r.name || r.email || r.id}
        </Link>
      ),
    },
    { key: "email", header: "Email", render: (r) => r.email || "—" },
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
      key: "kyc",
      header: "KYC",
      render: (r) => <AdminStatusBadge status={r.kycStatus} />,
    },
    {
      key: "age",
      header: "Age",
      render: (r) => (r.age != null ? String(r.age) : "—"),
    },
    {
      key: "created",
      header: "Created",
      render: (r) => formatAdminDate(r.createdAt),
    },
  ];

  function exportCsv() {
    downloadCsv(
      `mentees-page-${page}.csv`,
      rowsToCsv(rows as Record<string, unknown>[], [
        { key: "id", label: "id" },
        { key: "name", label: "name" },
        { key: "email", label: "email" },
        { key: "phone", label: "phone" },
        { key: "status", label: "status" },
        { key: "kycStatus", label: "kyc" },
        { key: "createdAt", label: "createdAt" },
      ])
    );
  }

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Mentees</h1>
        <p className="text-sm text-zinc-500">Learner accounts and identity status.</p>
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

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Mentees API not yet available"
          description="GET /admin/mentees will populate this table when the backend ships."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No mentees found" />}
            onRowClick={(r) => navigate(`/admin/mentees/${r.id}`)}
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
