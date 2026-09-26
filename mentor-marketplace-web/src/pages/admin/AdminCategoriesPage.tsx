import { useCallback, useEffect, useState } from "react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  fetchAdminCategories,
  type AdminCategoryItem,
} from "@/features/admin";

export function AdminCategoriesPage() {
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rows, setRows] = useState<AdminCategoryItem[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminCategories({ pageSize: 100 });
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setRows(res.data.items);
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const columns: AdminColumn<AdminCategoryItem>[] = [
    {
      key: "name",
      header: "Category",
      sticky: true,
      render: (r) => <span className="font-medium">{r.name || r.id}</span>,
    },
    { key: "parent", header: "Parent", render: (r) => r.parentName || "—" },
    {
      key: "mentors",
      header: "Mentors",
      render: (r) => (r.mentorCount != null ? String(r.mentorCount) : "—"),
    },
    {
      key: "active",
      header: "Active",
      render: (r) => (
        <AdminStatusBadge status={r.active === false ? "inactive" : "active"} />
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Categories</h1>
        <p className="text-sm text-zinc-500">Taxonomy used for mentor discovery and matching.</p>
      </div>
      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {unavailable && !loading ? (
        <AdminEmptyState
          title="Categories API not yet available"
          description="GET /admin/categories will populate this view when live."
        />
      ) : (
        <AdminDataTable
          columns={columns}
          rows={rows}
          loading={loading}
          empty={<AdminEmptyState title="No categories" />}
        />
      )}
    </div>
  );
}
