import { formatInrRupees } from "@/lib/money";
import type { PublicLearningPackage } from "@/types";

type Props = {
  packages: PublicLearningPackage[];
  selectedType?: string | null;
  onSelect?: (pkg: PublicLearningPackage) => void;
  title?: string;
  subtitle?: string;
  emphasizeProgress?: boolean;
};

export function LearningPackagePicker({
  packages,
  selectedType,
  onSelect,
  title = "How do you want to learn?",
  subtitle = "Choose how deeply you want to learn. Prices are set from this mentor’s session rate.",
  emphasizeProgress = true,
}: Props) {
  if (packages.length === 0) {
    return null;
  }

  return (
    <section className="space-y-4">
      <div>
        <h2
          className="text-xl font-semibold text-stone-900"
          style={{ fontFamily: "var(--font-display)" }}
        >
          {title}
        </h2>
        <p className="mt-1 text-sm text-stone-600">{subtitle}</p>
      </div>

      <div className="grid gap-3 sm:grid-cols-2">
        {packages.map((pkg) => {
          const selected = selectedType === pkg.packageType;
          const highlight =
            emphasizeProgress && pkg.packageType === "PROGRESS" && !selectedType;
          return (
            <button
              key={pkg.packageType}
              type="button"
              onClick={() => onSelect?.(pkg)}
              className={[
                "rounded-2xl border px-4 py-4 text-left transition",
                selected
                  ? "border-[#243B8F] bg-[#243B8F]/5 ring-1 ring-[#243B8F]/30"
                  : highlight
                    ? "border-[#243B8F]/35 bg-white"
                    : "border-stone-200 bg-white hover:border-stone-300",
              ].join(" ")}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <p className="font-semibold text-stone-900">{pkg.displayName}</p>
                  <p className="text-xs text-stone-500">{pkg.learnerLabel}</p>
                </div>
                {pkg.savingsAmount > 0 ? (
                  <span className="rounded-md bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-800">
                    Save {formatInrRupees(pkg.savingsAmount)}
                  </span>
                ) : null}
              </div>
              <p className="mt-3 text-2xl font-bold tabular-nums text-stone-900">
                {formatInrRupees(pkg.learnerPaidAmount)}
              </p>
              <p className="mt-1 text-sm text-stone-600">
                {pkg.classCount} {pkg.classCount === 1 ? "class" : "classes"} ·{" "}
                {formatInrRupees(pkg.learnerPricePerClass)} / class
              </p>
              {pkg.discountPercent > 0 ? (
                <p className="mt-1 text-xs text-stone-500">
                  {pkg.discountPercent}% package discount
                </p>
              ) : null}
            </button>
          );
        })}
      </div>
    </section>
  );
}
