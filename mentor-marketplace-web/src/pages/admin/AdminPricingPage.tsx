import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminPagination } from "@/components/admin/AdminPagination";
import {
  fetchAdminMentors,
  formatAdminMoney,
  type AdminMentorListItem,
} from "@/features/admin";

/** Read-only monitoring of mentor rates when mentors API exists; otherwise empty with explanation. */
export function AdminPricingPage() {
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [rows, setRows] = useState<AdminMentorListItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    const res = await fetchAdminMentors({ page, pageSize });
    setLoading(false);
    setUnavailable(res.unavailable);
    setRows(res.data.items);
    setTotal(res.data.total);
    setTotalPages(res.data.totalPages);
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminMentorListItem>[] = [
    {
      key: "name",
      header: "Mentor",
      sticky: true,
      render: (r) => r.name || r.email || r.id,
    },
    {
      key: "rate",
      header: "Hourly rate",
      render: (r) => formatAdminMoney(r.hourlyRate) ?? "—",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => r.status || "—",
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Pricing</h1>
        <p className="text-sm text-zinc-500">
          Read-only monitoring of mentor rates. Dedicated pricing controls are coming soon.
        </p>
      </div>

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Pricing monitoring unavailable"
          description="When GET /admin/mentors (or a dedicated pricing API) is live, mentor hourly rates will appear here for monitoring. Editing platform prices is not supported in this phase."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={
              <AdminEmptyState
                title="No rate data"
                description="No mentor rates returned for monitoring."
              />
            }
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
