import type { AdminTimelineEvent } from "@/features/admin";
import { formatAdminDate } from "@/features/admin";

const DOT: Record<string, string> = {
  neutral: "bg-zinc-400",
  success: "bg-emerald-500",
  warn: "bg-amber-500",
  danger: "bg-rose-500",
};

export function AdminTimeline({
  events,
  emptyLabel = "No timeline events.",
}: {
  events: AdminTimelineEvent[] | null | undefined;
  emptyLabel?: string;
}) {
  if (!events || events.length === 0) {
    return <p className="text-sm text-zinc-500">{emptyLabel}</p>;
  }

  return (
    <ol className="relative space-y-4 border-l border-zinc-200 pl-4">
      {events.map((ev, i) => (
        <li key={ev.id ?? `${ev.at}-${i}`} className="relative">
          <span
            className={`absolute -left-[1.3rem] top-1.5 h-2.5 w-2.5 rounded-full ring-2 ring-white ${
              DOT[ev.tone ?? "neutral"]
            }`}
          />
          <p className="text-sm font-medium text-zinc-900">{ev.label}</p>
          {ev.detail && (
            <p className="mt-0.5 text-sm text-zinc-600">{ev.detail}</p>
          )}
          {ev.at && (
            <p className="mt-0.5 text-xs text-zinc-400">{formatAdminDate(ev.at)}</p>
          )}
        </li>
      ))}
    </ol>
  );
}
