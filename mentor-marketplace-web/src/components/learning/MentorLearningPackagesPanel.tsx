import { useEffect, useState } from "react";
import { Info } from "lucide-react";
import { normalizeApiError } from "@/lib/apiError";
import { formatInrRupees } from "@/lib/money";
import { endpoints, httpClient } from "@/services/api";
import type { LearningPackageType, MentorPackageOffering } from "@/types";

type Envelope = { data: MentorPackageOffering[] };

export function MentorLearningPackagesPanel({ onBack }: { onBack?: () => void }) {
  const [offerings, setOfferings] = useState<MentorPackageOffering[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [savedFlash, setSavedFlash] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    httpClient
      .get<Envelope>(endpoints.mentorsMeLearningPackages)
      .then((res) => {
        if (!cancelled) setOfferings(res.data.data ?? []);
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

  async function toggle(packageType: LearningPackageType, enabled: boolean) {
    setSaving(true);
    setError(null);
    setSavedFlash(false);
    const next = offerings.map((o) =>
      o.packageType === packageType ? { ...o, enabled } : o
    );
    setOfferings(next);
    try {
      const { data } = await httpClient.put<Envelope>(
        endpoints.mentorsMeLearningPackages,
        {
          offerings: next.map((o) => ({
            packageType: o.packageType,
            enabled: o.enabled,
          })),
        }
      );
      setOfferings(data.data ?? next);
      setSavedFlash(true);
    } catch (err) {
      setError(normalizeApiError(err));
      // reload authoritative state
      try {
        const res = await httpClient.get<Envelope>(endpoints.mentorsMeLearningPackages);
        setOfferings(res.data.data ?? []);
      } catch {
        /* keep optimistic */
      }
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <div className="skeleton-line h-48 rounded-2xl" />;
  }

  return (
    <div className="space-y-6">
      <div>
        {onBack ? (
          <button type="button" onClick={onBack} className="link-back mb-3">
            <span aria-hidden>←</span> Back
          </button>
        ) : null}
        <h1
          className="text-3xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          Learning Packages
        </h1>
        <p className="mt-2 text-muted-foreground">
          Offer learners a few ways to learn with you. Package discounts are
          automatically calculated from your session rate.
        </p>
        <p className="mt-3 flex gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm text-slate-700">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#243B8F]" />
          Your package discount is applied to your earnings, while MentiMentor’s
          platform fee is calculated from the original session value.
        </p>
      </div>

      {error ? <div className="alert-error text-sm">{error}</div> : null}
      {savedFlash ? (
        <p className="text-sm text-emerald-700" role="status">
          Package availability saved.
        </p>
      ) : null}

      <div className="space-y-3">
        {offerings.map((pkg) => (
          <div
            key={pkg.packageType}
            className="rounded-2xl border border-slate-200 bg-white px-5 py-4"
          >
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <p className="font-semibold text-foreground">{pkg.displayName}</p>
                <p className="text-sm text-muted-foreground">
                  {pkg.classCount} {pkg.classCount === 1 ? "class" : "classes"} ·{" "}
                  {pkg.discountPercent}% discount
                </p>
              </div>
              <label className="flex cursor-pointer items-center gap-2 text-sm font-medium text-foreground">
                <input
                  type="checkbox"
                  className="h-4 w-4 rounded border-slate-300"
                  checked={pkg.enabled}
                  disabled={saving}
                  onChange={(e) => toggle(pkg.packageType, e.target.checked)}
                />
                Offer this package
              </label>
            </div>

            {pkg.enabled ? (
              <div className="mt-4 space-y-3">
                <div className="grid gap-3 sm:grid-cols-3">
                  <div className="rounded-xl bg-slate-50 px-4 py-3">
                    <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
                      Learner pays
                    </p>
                    <p className="mt-1 text-xl font-bold tabular-nums text-slate-900">
                      {formatInrRupees(pkg.learnerPaidAmount)}
                    </p>
                    <p className="text-sm text-slate-600">
                      {formatInrRupees(pkg.learnerPricePerClass)} / class
                    </p>
                  </div>
                  <div className="rounded-xl bg-slate-50 px-4 py-3">
                    <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
                      MentiMentor fee
                    </p>
                    <p className="mt-1 text-xl font-bold tabular-nums text-slate-900">
                      {formatInrRupees(pkg.platformCommissionAmount ?? 0)}
                    </p>
                    <p className="text-sm text-slate-600">On original package value</p>
                  </div>
                  <div className="rounded-xl bg-[#101A5C]/5 px-4 py-3">
                    <p className="text-xs font-medium uppercase tracking-wide text-[#243B8F]">
                      You earn
                    </p>
                    <p className="mt-1 text-xl font-bold tabular-nums text-[#101A5C]">
                      {formatInrRupees(pkg.mentorPayoutAmount)}
                    </p>
                    <p className="text-sm text-[#243B8F]/80">
                      {formatInrRupees(pkg.mentorPayoutPerClass)} / class
                    </p>
                  </div>
                </div>
              </div>
            ) : null}
          </div>
        ))}
      </div>
    </div>
  );
}
