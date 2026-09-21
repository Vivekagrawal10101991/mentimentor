/** Format whole INR rupees from backend BigDecimal/number values. */
export function formatInrRupees(amount: number | string | null | undefined): string {
  const n = typeof amount === "string" ? Number(amount) : Number(amount ?? 0);
  if (!Number.isFinite(n)) {
    return "₹0";
  }
  return `₹${Math.round(n).toLocaleString("en-IN", { maximumFractionDigits: 0 })}`;
}

export function formatExpiryDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleDateString("en-IN", {
    day: "numeric",
    month: "short",
    year: "numeric",
  });
}
