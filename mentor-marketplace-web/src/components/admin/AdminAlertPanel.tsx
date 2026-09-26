import { Link } from "react-router-dom";
import { AlertTriangle, Info, OctagonAlert } from "lucide-react";
import type { AdminAlertItem } from "@/features/admin";

const STYLE = {
  info: {
    wrap: "border-sky-200 bg-sky-50 text-sky-950",
    Icon: Info,
  },
  warn: {
    wrap: "border-amber-200 bg-amber-50 text-amber-950",
    Icon: AlertTriangle,
  },
  critical: {
    wrap: "border-rose-200 bg-rose-50 text-rose-950",
    Icon: OctagonAlert,
  },
} as const;

export function AdminAlertPanel({
  alerts,
  emptyLabel = "No active alerts.",
}: {
  alerts: AdminAlertItem[] | null | undefined;
  emptyLabel?: string;
}) {
  if (!alerts || alerts.length === 0) {
    return (
      <div className="rounded-lg border border-dashed border-zinc-200 bg-white px-4 py-6 text-center text-sm text-zinc-500">
        {emptyLabel}
      </div>
    );
  }

  return (
    <ul className="space-y-2">
      {alerts.map((alert) => {
        const style = STYLE[alert.severity] ?? STYLE.info;
        const Icon = style.Icon;
        const inner = (
          <div
            className={`flex items-start gap-3 rounded-lg border px-3 py-2.5 ${style.wrap}`}
          >
            <Icon className="mt-0.5 h-4 w-4 shrink-0" />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold">
                {alert.title}
                {typeof alert.count === "number" && (
                  <span className="ml-2 rounded bg-white/60 px-1.5 py-0.5 text-xs font-bold">
                    {alert.count}
                  </span>
                )}
              </p>
              {alert.detail && (
                <p className="mt-0.5 text-sm opacity-90">{alert.detail}</p>
              )}
            </div>
          </div>
        );
        return (
          <li key={alert.id}>
            {alert.href ? (
              <Link to={alert.href} className="block transition hover:opacity-90">
                {inner}
              </Link>
            ) : (
              inner
            )}
          </li>
        );
      })}
    </ul>
  );
}
