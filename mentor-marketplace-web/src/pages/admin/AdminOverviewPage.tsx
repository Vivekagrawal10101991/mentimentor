import { useCallback, useEffect, useState } from "react";
import { AdminAlertPanel } from "@/components/admin/AdminAlertPanel";
import { AdminChart } from "@/components/admin/AdminChart";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminKpiCard } from "@/components/admin/AdminKpiCard";
import {
  fetchAdminOverview,
  formatAdminMetric,
  type AdminAlertItem,
  type AdminChartSeries,
  type AdminKpiValue,
  type AdminTimeRange,
} from "@/features/admin";

const RANGES: { value: AdminTimeRange; label: string }[] = [
  { value: "today", label: "Today" },
  { value: "7d", label: "7d" },
  { value: "30d", label: "30d" },
  { value: "90d", label: "90d" },
  { value: "custom", label: "Custom" },
];

function normalizeKpis(
  raw: AdminKpiValue[] | Record<string, number | string | null> | undefined
): AdminKpiValue[] {
  if (!raw) return [];
  if (Array.isArray(raw)) return raw;
  return Object.entries(raw).map(([key, value]) => ({
    key,
    label: key
      .replace(/([A-Z])/g, " $1")
      .replace(/_/g, " ")
      .replace(/^\w/, (c) => c.toUpperCase()),
    value,
  }));
}

export function AdminOverviewPage() {
  const [range, setRange] = useState<AdminTimeRange>("30d");
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [kpis, setKpis] = useState<AdminKpiValue[]>([]);
  const [alerts, setAlerts] = useState<AdminAlertItem[]>([]);
  const [trends, setTrends] = useState<AdminChartSeries[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await fetchAdminOverview(range);
    setLoading(false);
    if (res.unavailable) {
      setUnavailable(true);
      setKpis([]);
      setAlerts([]);
      setTrends([]);
      return;
    }
    if (res.error) {
      setError(res.error);
      setUnavailable(false);
      return;
    }
    setUnavailable(false);
    setKpis(normalizeKpis(res.data?.kpis));
    setAlerts(res.data?.alerts ?? []);
    setTrends(res.data?.trends ?? []);
  }, [range]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-zinc-900">Overview</h1>
          <p className="text-sm text-zinc-500">
            Operational snapshot for the selected period.
          </p>
        </div>
        <div className="flex flex-wrap gap-1 rounded-md border border-zinc-200 bg-white p-1">
          {RANGES.map((r) => (
            <button
              key={r.value}
              type="button"
              onClick={() => setRange(r.value)}
              className={`rounded px-2.5 py-1 text-xs font-medium ${
                range === r.value
                  ? "bg-zinc-900 text-white"
                  : "text-zinc-600 hover:bg-zinc-50"
              }`}
            >
              {r.label}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {loading && <p className="text-sm text-zinc-500">Loading overview…</p>}

      {!loading && unavailable && (
        <AdminEmptyState
          title="Overview API not yet available"
          description="Backend endpoints are being rolled out. KPI cards and charts will appear here once GET /admin/overview is live."
        />
      )}

      {!loading && !unavailable && (
        <>
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
            {kpis.length === 0 ? (
              <div className="sm:col-span-2 xl:col-span-4">
                <AdminEmptyState
                  title="No KPIs returned"
                  description="The overview response did not include KPI values."
                />
              </div>
            ) : (
              kpis.map((kpi) => (
                <AdminKpiCard
                  key={kpi.key}
                  label={kpi.label}
                  value={
                    typeof kpi.value === "number"
                      ? formatAdminMetric(kpi.value)
                      : kpi.value
                  }
                  delta={kpi.delta}
                  href={kpi.href}
                  unavailable={kpi.unavailable || kpi.value == null}
                />
              ))
            )}
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <section>
              <h2 className="mb-2 text-sm font-semibold text-zinc-900">Alerts</h2>
              <AdminAlertPanel alerts={alerts} />
            </section>
            <div className="space-y-4">
              {trends.length === 0 ? (
                <AdminChart title="Trends" series={null} />
              ) : (
                trends.map((s) => (
                  <AdminChart
                    key={s.key}
                    title={s.label}
                    series={s}
                    type={s.key.includes("line") ? "line" : "bar"}
                  />
                ))
              )}
            </div>
          </div>
        </>
      )}
    </div>
  );
}
