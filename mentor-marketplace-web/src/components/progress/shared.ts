import type { PaymentRow, RatingKey } from "@/types/progress";

export const cardClass = "rounded-2xl border border-[#243B8F]/15 bg-white p-5";
export const cardTitle = "text-lg font-semibold text-[#101A5C]";
export const primaryButton =
  "inline-flex items-center justify-center gap-2 rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C] disabled:opacity-50";
export const plainButton =
  "inline-flex items-center justify-center gap-2 rounded-xl border border-[#243B8F]/30 bg-white px-4 py-2.5 text-sm font-medium text-[#243B8F] transition hover:border-[#243B8F] disabled:opacity-50";
export const fieldClass =
  "w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-base text-slate-900 outline-none focus:border-[#243B8F]";
export const alertClass = "rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900";

/** The five points a mentor rates after each class. */
export const RATING_POINTS: { key: RatingKey; label: string; hint: string }[] = [
  { key: "attention", label: "Attention", hint: "Stayed focused during the class" },
  { key: "understanding", label: "Understanding", hint: "Understood what was taught" },
  { key: "participation", label: "Participation", hint: "Asked and answered questions" },
  { key: "homework", label: "Homework", hint: "Finished the work given earlier" },
  { key: "punctuality", label: "Punctuality", hint: "Joined on time and stayed to the end" },
];

export function formatDate(iso: string): string {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
}

export function percent(right: number, total: number): number {
  return total === 0 ? 0 : Math.round((right / total) * 100);
}

export function plural(n: number, one: string, many: string): string {
  return `${n.toLocaleString("en-IN")} ${n === 1 ? one : many}`;
}

export function rupees(amount: number): string {
  const digits = Number.isInteger(amount) ? 0 : 2;
  return `₹${amount.toLocaleString("en-IN", { minimumFractionDigits: digits, maximumFractionDigits: digits })}`;
}

export function paymentTitle(payment: PaymentRow): string {
  if (payment.classCount !== null) return `Package of ${plural(payment.classCount, "class", "classes")}`;
  return payment.classTime ? `Class on ${formatDate(payment.classTime)}` : "Class";
}
