import { Link } from "react-router-dom";
import { AdminUnavailable } from "./AdminUnavailable";

export function AdminKpiCard({
  label,
  value,
  delta,
  href,
  unavailable,
  hint,
}: {
  label: string;
  value: string | number | null | undefined;
  delta?: number | null;
  href?: string;
  unavailable?: boolean;
  hint?: string;
}) {
  const missing =
    unavailable || value === null || value === undefined || value === "";

  const body = (
    <div className="rounded-lg border border-[var(--admin-border)] bg-[var(--admin-surface)] p-4 shadow-sm transition hover:border-zinc-300">
      <p className="text-xs font-medium uppercase tracking-wide text-zinc-500">
        {label}
      </p>
      {missing ? (
        <div className="mt-2">
          <AdminUnavailable label={hint || "Not yet available"} />
        </div>
      ) : (
        <p className="mt-2 text-2xl font-semibold tracking-tight text-zinc-900">
          {value}
        </p>
      )}
      {typeof delta === "number" && Number.isFinite(delta) && !missing && (
        <p
          className={`mt-1 text-xs font-medium ${
            delta >= 0 ? "text-emerald-700" : "text-rose-700"
          }`}
        >
          {delta >= 0 ? "+" : ""}
          {delta.toLocaleString()}% vs prior
        </p>
      )}
    </div>
  );

  if (href) {
    return (
      <Link to={href} className="block focus:outline-none focus-visible:ring-2 focus-visible:ring-zinc-400">
        {body}
      </Link>
    );
  }
  return body;
}
