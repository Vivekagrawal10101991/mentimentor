import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { Download } from "lucide-react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminFilterBar } from "@/components/admin/AdminFilterBar";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  downloadCsv,
  fetchAdminBookings,
  formatAdminDate,
  formatAdminMoney,
  rowsToCsv,
  type AdminBookingListItem,
} from "@/features/admin";

export function AdminBookingsPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialStatus = searchParams.get("status") || "";
  const [filters, setFilters] = useState({ q: "", status: initialStatus });
  const [applied, setApplied] = useState({ q: "", status: initialStatus });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminBookingListItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminBookings({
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

  const columns: AdminColumn<AdminBookingListItem>[] = [
    {
      key: "id",
      header: "Booking",
      sticky: true,
      render: (r) => (
        <Link
          to={`/admin/bookings/${r.id}`}
          className="font-mono text-xs font-medium text-zinc-900 hover:underline"
          onClick={(e) => e.stopPropagation()}
        >
          {r.id.slice(0, 8)}…
        </Link>
      ),
    },
    {
      key: "mentor",
      header: "Mentor",
      render: (r) =>
        r.mentorId ? (
          <Link
            to={`/admin/mentors/${r.mentorId}`}
            className="hover:underline"
            onClick={(e) => e.stopPropagation()}
          >
            {r.mentorName || r.mentorId}
          </Link>
        ) : (
          r.mentorName || "—"
        ),
    },
    {
      key: "mentee",
      header: "Mentee",
      render: (r) =>
        r.menteeId ? (
          <Link
            to={`/admin/mentees/${r.menteeId}`}
            className="hover:underline"
            onClick={(e) => e.stopPropagation()}
          >
            {r.menteeName || r.menteeId}
          </Link>
        ) : (
          r.menteeName || "—"
        ),
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "scheduled",
      header: "Scheduled",
      render: (r) => formatAdminDate(r.scheduledAt),
    },
    {
      key: "amount",
      header: "Amount",
      render: (r) => formatAdminMoney(r.amount) ?? "—",
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Bookings & Sessions</h1>
        <p className="text-sm text-zinc-500">Operational view of bookings across the marketplace.</p>
      </div>

      <AdminFilterBar
        fields={[
          { key: "q", label: "Search", placeholder: "ID or name" },
          {
            key: "status",
            label: "Status",
            type: "select",
            options: [
              { value: "PENDING", label: "Pending" },
              { value: "CONFIRMED", label: "Confirmed" },
              { value: "COMPLETED", label: "Completed" },
              { value: "CANCELLED", label: "Cancelled" },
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
            onClick={() =>
              downloadCsv(
                `bookings-page-${page}.csv`,
                rowsToCsv(rows as Record<string, unknown>[], [
                  { key: "id", label: "id" },
                  { key: "mentorName", label: "mentor" },
                  { key: "menteeName", label: "mentee" },
                  { key: "status", label: "status" },
                  { key: "scheduledAt", label: "scheduledAt" },
                  { key: "amount", label: "amount" },
                ])
              )
            }
            disabled={rows.length === 0}
            className="inline-flex h-9 items-center gap-1.5 rounded-md border border-zinc-200 bg-white px-3 text-sm font-medium text-zinc-700 disabled:opacity-40"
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
          title="Bookings API not yet available"
          description="GET /admin/bookings will populate this table when the backend ships."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No bookings found" />}
            onRowClick={(r) => navigate(`/admin/bookings/${r.id}`)}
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
