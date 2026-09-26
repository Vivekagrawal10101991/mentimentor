import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import { AssessmentIntegrityAnalyticsPanel } from "@/components/admin/AssessmentIntegrityPanels";
import {
  fetchAdminAssessments,
  formatAdminDate,
  type AdminAssessmentListItem,
} from "@/features/admin";

export function AdminAssessmentsPage() {
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminAssessmentListItem[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminAssessments({ page, pageSize });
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

  const columns: AdminColumn<AdminAssessmentListItem>[] = [
    {
      key: "mentor",
      header: "Mentor",
      sticky: true,
      render: (r) =>
        r.mentorId ? (
          <Link to={`/admin/mentors/${r.mentorId}`} className="font-medium hover:underline">
            {r.mentorName || r.mentorId}
          </Link>
        ) : (
          r.mentorName || "—"
        ),
    },
    {
      key: "type",
      header: "Type",
      render: (r) => r.assessmentType || "—",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "flag",
      header: "Review",
      render: (r) => <AdminStatusBadge status={r.reviewFlag} />,
    },
    {
      key: "warnings",
      header: "Warnings",
      render: (r) => (r.warnings != null ? String(r.warnings) : "—"),
    },
    {
      key: "updated",
      header: "Updated",
      render: (r) => formatAdminDate(r.updatedAt),
    },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Assessments</h1>
        <p className="text-sm text-zinc-500">
          Integrity signals for admin review only — not shown to mentors or mentees.
        </p>
      </div>

      <AssessmentIntegrityAnalyticsPanel />

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {unavailable && !loading ? (
        <AdminEmptyState
          title="Assessments list API not yet available"
          description="Analytics above still use existing integrity endpoints. GET /admin/assessments will fill the table when live."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No assessment rows" />}
            rowKey={(r, i) => r.id || `${r.mentorId}-${i}`}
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
