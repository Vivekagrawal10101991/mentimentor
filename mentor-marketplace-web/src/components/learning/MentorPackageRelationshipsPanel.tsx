import { useEffect, useState } from "react";
import { normalizeApiError } from "@/lib/apiError";
import { formatExpiryDate, formatInrRupees } from "@/lib/money";
import { endpoints, httpClient } from "@/services/api";
import type { PurchasedLearningPackage } from "@/types";

type Envelope = { data: PurchasedLearningPackage[] };

export function MentorPackageRelationshipsPanel({ onBack }: { onBack?: () => void }) {
  const [rows, setRows] = useState<PurchasedLearningPackage[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<Envelope>(endpoints.mentorsMeLearningPackageRelationships)
      .then((res) => {
        if (!cancelled) setRows(res.data.data ?? []);
      })
      .catch((err) => {
        if (!cancelled) setError(normalizeApiError(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="space-y-6">
      {onBack ? (
        <button type="button" onClick={onBack} className="link-back">
          <span aria-hidden>←</span> Back
        </button>
      ) : null}
      <div>
        <h1
          className="text-3xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          Package learners
        </h1>
        <p className="mt-2 text-muted-foreground">
          Active package relationships and remaining sessions.
        </p>
      </div>

      {loading ? <div className="skeleton-line h-32 rounded-2xl" /> : null}
      {error ? <div className="alert-error text-sm">{error}</div> : null}

      {!loading && rows.length === 0 ? (
        <p className="text-sm text-muted-foreground">No package purchases yet.</p>
      ) : null}

      <div className="space-y-3">
        {rows.map((row) => (
          <div
            key={row.id}
            className="rounded-2xl border border-slate-200 bg-white px-5 py-4"
          >
            <p className="font-semibold text-foreground">{row.menteeName}</p>
            <p className="text-sm text-muted-foreground">
              {row.displayName} · {row.purchasedClassCount} classes · {row.status}
            </p>
            <p className="mt-2 text-sm text-slate-700">
              {row.completedClassCount} completed · {row.remainingClassCount}{" "}
              remaining
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Expires {formatExpiryDate(row.expiresAt)}
              {row.mentorPayoutAmount != null
                ? ` · Your package payout ${formatInrRupees(row.mentorPayoutAmount)}`
                : ""}
            </p>
          </div>
        ))}
      </div>
    </div>
  );
}
