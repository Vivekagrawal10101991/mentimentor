import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminKpiCard } from "@/components/admin/AdminKpiCard";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  fetchAdminPackages,
  fetchAdminPackagesSummary,
  formatAdminDate,
  formatAdminMetric,
  formatAdminMoney,
  type AdminPackageItem,
  type AdminPackagesSummary,
} from "@/features/admin";

export function AdminPackagesPage() {
  const [page, setPage] = useState(1);
  const [summary, setSummary] = useState<AdminPackagesSummary | null>(null);
  const [summaryUnavailable, setSummaryUnavailable] = useState(false);
  const [rows, setRows] = useState<AdminPackageItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const [sumRes, listRes] = await Promise.all([
      fetchAdminPackagesSummary(),
      fetchAdminPackages({ page, pageSize }),
    ]);
    setLoading(false);
    setSummaryUnavailable(sumRes.unavailable);
    setSummary(sumRes.data);
    setUnavailable(listRes.unavailable);
    if (sumRes.error || listRes.error) setError(sumRes.error || listRes.error);
    setRows(listRes.data.items);
    setTotal(listRes.data.total);
    setTotalPages(listRes.data.totalPages);
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminPackageItem>[] = [
    {
      key: "title",
      header: "Package",
      sticky: true,
      render: (r) => <span className="font-medium">{r.title || r.id}</span>,
    },
    { key: "mentor", header: "Mentor", render: (r) => r.mentorName || "—" },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "price",
      header: "Price",
      render: (r) => formatAdminMoney(r.price) ?? "—",
    },
    {
      key: "purchases",
      header: "Purchases",
      render: (r) => (r.purchases != null ? String(r.purchases) : "—"),
    },
    {
      key: "created",
      header: "Created",
      render: (r) => formatAdminDate(r.createdAt),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Packages</h1>
        <p className="text-sm text-zinc-500">Learning package inventory and purchase volume.</p>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {summaryUnavailable && !loading ? null : (
        <div className="grid gap-3 sm:grid-cols-3">
          <AdminKpiCard
            label="Active packages"
            value={formatAdminMetric(summary?.activePackages)}
            unavailable={summary?.activePackages == null}
          />
          <AdminKpiCard
            label="Total purchases"
            value={formatAdminMetric(summary?.totalPurchases)}
            unavailable={summary?.totalPurchases == null}
          />
          <AdminKpiCard
            label="Revenue"
            value={formatAdminMoney(summary?.revenue)}
            unavailable={summary?.revenue == null}
          />
        </div>
      )}

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Packages API not yet available"
          description="GET /admin/packages will populate this table when live."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No packages" />}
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
