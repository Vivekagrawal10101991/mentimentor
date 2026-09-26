const TONES: Record<string, string> = {
  success: "bg-emerald-50 text-emerald-800 border-emerald-200",
  warn: "bg-amber-50 text-amber-900 border-amber-200",
  danger: "bg-rose-50 text-rose-800 border-rose-200",
  info: "bg-sky-50 text-sky-800 border-sky-200",
  neutral: "bg-zinc-50 text-zinc-700 border-zinc-200",
  pending: "bg-amber-50 text-amber-900 border-amber-200",
  approved: "bg-emerald-50 text-emerald-800 border-emerald-200",
  rejected: "bg-rose-50 text-rose-800 border-rose-200",
  active: "bg-emerald-50 text-emerald-800 border-emerald-200",
  suspended: "bg-rose-50 text-rose-800 border-rose-200",
  completed: "bg-emerald-50 text-emerald-800 border-emerald-200",
  cancelled: "bg-zinc-100 text-zinc-600 border-zinc-200",
  open: "bg-amber-50 text-amber-900 border-amber-200",
  resolved: "bg-emerald-50 text-emerald-800 border-emerald-200",
};

function toneFor(status: string): string {
  const key = status.toLowerCase().replace(/\s+/g, "_");
  if (TONES[key]) return TONES[key];
  if (key.includes("suspend") || key.includes("reject") || key.includes("fail")) {
    return TONES.danger;
  }
  if (key.includes("pending") || key.includes("review") || key.includes("open")) {
    return TONES.warn;
  }
  if (
    key.includes("approv") ||
    key.includes("active") ||
    key.includes("complete") ||
    key.includes("success")
  ) {
    return TONES.success;
  }
  return TONES.neutral;
}

export function AdminStatusBadge({
  status,
  tone,
}: {
  status: string | null | undefined;
  tone?: keyof typeof TONES;
}) {
  if (!status) {
    return <span className="text-xs text-zinc-400">—</span>;
  }
  const cls = tone ? TONES[tone] ?? TONES.neutral : toneFor(status);
  return (
    <span
      className={`inline-flex items-center rounded border px-1.5 py-0.5 text-[11px] font-semibold uppercase tracking-wide ${cls}`}
    >
      {status}
    </span>
  );
}
