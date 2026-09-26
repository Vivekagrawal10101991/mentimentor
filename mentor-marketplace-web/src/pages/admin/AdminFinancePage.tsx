import { useCallback, useEffect, useState } from "react";
import { Download } from "lucide-react";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminFilterBar } from "@/components/admin/AdminFilterBar";
import { AdminKpiCard } from "@/components/admin/AdminKpiCard";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import { AdminUnavailable } from "@/components/admin/AdminUnavailable";
import {
  downloadCsv,
  fetchAdminFinanceSummary,
  fetchAdminTransactions,
  formatAdminDate,
  formatAdminMoney,
  rowsToCsv,
  type AdminFinanceSummary,
  type AdminTransaction,
} from "@/features/admin";

export function AdminFinancePage() {
  const [filters, setFilters] = useState({ q: "", status: "" });
  const [applied, setApplied] = useState({ q: "", status: "" });
  const [page, setPage] = useState(1);
  const [summary, setSummary] = useState<AdminFinanceSummary | null>(null);
  const [summaryUnavailable, setSummaryUnavailable] = useState(false);
  const [rows, setRows] = useState<AdminTransaction[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [txUnavailable, setTxUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const pageSize = 20;

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const [sumRes, txRes] = await Promise.all([
      fetchAdminFinanceSummary(),
      fetchAdminTransactions({
        page,
        pageSize,
        q: applied.q || undefined,
        status: applied.status || undefined,
      }),
    ]);
    setLoading(false);
    setSummaryUnavailable(sumRes.unavailable);
    setSummary(sumRes.data);
    if (sumRes.error) setError(sumRes.error);
    setTxUnavailable(txRes.unavailable);
    if (txRes.error && !sumRes.error) setError(txRes.error);
    setRows(txRes.data.items);
    setTotal(txRes.data.total);
    setTotalPages(txRes.data.totalPages);
  }, [page, applied]);

  useEffect(() => {
    void load();
  }, [load]);

  const currency = summary?.currency || "INR";

  const columns: AdminColumn<AdminTransaction>[] = [
    {
      key: "id",
      header: "Txn",
      sticky: true,
      render: (r) => (
        <span className="font-mono text-xs">{r.id.slice(0, 10)}…</span>
      ),
    },
    {
      key: "type",
      header: "Type",
      render: (r) => r.type || "—",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => <AdminStatusBadge status={r.status} />,
    },
    {
      key: "amount",
      header: "Amount",
      render: (r) => formatAdminMoney(r.amount, r.currency || currency) ?? "—",
    },
    {
      key: "gateway",
      header: "Gateway fee",
      render: (r) =>
        r.gatewayFee == null ? (
          <AdminUnavailable />
        ) : (
          formatAdminMoney(r.gatewayFee, r.currency || currency)
        ),
    },
    {
      key: "net",
      header: "Net",
      render: (r) =>
        r.net == null ? (
          <AdminUnavailable />
        ) : (
          formatAdminMoney(r.net, r.currency || currency)
        ),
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
        <h1 className="text-xl font-semibold text-zinc-900">Earnings</h1>
        <p className="text-sm text-zinc-500">
          Finance summary and transactions. Missing fee metrics stay marked unavailable.
        </p>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {summaryUnavailable && !loading ? (
        <AdminEmptyState
          title="Finance summary not yet available"
          description="GET /admin/finance/summary will populate KPI cards when live."
        />
      ) : (
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <AdminKpiCard
            label="GMV"
            value={formatAdminMoney(summary?.gmv, currency)}
            unavailable={summary?.gmv == null}
          />
          <AdminKpiCard
            label="Mentor payouts"
            value={formatAdminMoney(summary?.mentorPayouts, currency)}
            unavailable={summary?.mentorPayouts == null}
          />
          <AdminKpiCard
            label="Platform revenue"
            value={formatAdminMoney(
              summary?.platformFees ?? summary?.platformRevenue,
              currency
            )}
            unavailable={
              (summary?.platformFees ?? summary?.platformRevenue) == null
            }
          />
          <AdminKpiCard
            label="Gateway fees"
            value={formatAdminMoney(summary?.gatewayFees, currency)}
            unavailable={
              summary?.paymentGatewayFeesAvailable === false ||
              summary?.gatewayFees == null
            }
            hint="Payment data not yet available"
          />
          <AdminKpiCard
            label="Net contribution"
            value={formatAdminMoney(summary?.netContribution, currency)}
            unavailable={
              summary?.netContributionAvailable === false ||
              summary?.netContribution == null
            }
            hint="Not yet available"
          />
          <AdminKpiCard
            label="Refunds"
            value={formatAdminMoney(summary?.refunds, currency)}
            unavailable={summary?.refunds == null}
          />
        </div>
      )}

      <AdminFilterBar
        fields={[
          { key: "q", label: "Search", placeholder: "Txn or booking id" },
          {
            key: "status",
            label: "Status",
            type: "select",
            options: [
              { value: "SUCCESS", label: "Success" },
              { value: "PENDING", label: "Pending" },
              { value: "FAILED", label: "Failed" },
              { value: "REFUNDED", label: "Refunded" },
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
                `transactions-page-${page}.csv`,
                rowsToCsv(rows as Record<string, unknown>[], [
                  { key: "id", label: "id" },
                  { key: "type", label: "type" },
                  { key: "status", label: "status" },
                  { key: "amount", label: "amount" },
                  { key: "createdAt", label: "createdAt" },
                ])
              )
            }
            disabled={rows.length === 0}
            className="inline-flex h-9 items-center gap-1.5 rounded-md border border-zinc-200 bg-white px-3 text-sm font-medium disabled:opacity-40"
            title="Exports current page only"
          >
            <Download className="h-4 w-4" />
            CSV
          </button>
        }
      />

      {txUnavailable && !loading ? (
        <AdminEmptyState
          title="Transactions not yet available"
          description="GET /admin/finance/transactions will populate this table when live."
        />
      ) : (
        <>
          <AdminDataTable
            columns={columns}
            rows={rows}
            loading={loading}
            empty={<AdminEmptyState title="No transactions" />}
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
