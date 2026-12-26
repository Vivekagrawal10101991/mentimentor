import { useState } from "react";

export interface Column {
  key: string;
  /** Shown under the chart for the first and last column, and in the tooltip. */
  label: string;
  value: number;
  /** The value in words, for the tooltip and screen readers. */
  valueText: string;
}

/** One series of columns over time. Each column can be hovered, tapped or reached with the keyboard. */
export function ColumnChart({
  columns,
  max,
  tick,
  title,
}: {
  columns: Column[];
  max: number;
  tick: (value: number) => string;
  title: string;
}) {
  const [active, setActive] = useState<string | null>(null);
  const shownIndex = columns.findIndex((c) => c.key === active);
  const shown = columns[shownIndex];
  const centre = ((shownIndex + 0.5) / columns.length) * 100;
  return (
    <figure aria-label={title} className="m-0">
      <div className="flex">
        <div className="relative mr-2 h-36 w-9 shrink-0 text-right text-xs tabular-nums text-slate-500" aria-hidden>
          <span className="absolute right-0 top-0 -translate-y-1/2">{tick(max)}</span>
          <span className="absolute right-0 top-1/2 -translate-y-1/2">{tick(max / 2)}</span>
          <span className="absolute bottom-0 right-0 translate-y-1/2">{tick(0)}</span>
        </div>
        <div className="relative h-36 flex-1">
          <div className="absolute inset-x-0 top-0 border-t border-slate-200" />
          <div className="absolute inset-x-0 top-1/2 border-t border-slate-200" />
          <div className="absolute inset-x-0 bottom-0 border-t border-slate-300" />
          <ul className="absolute inset-0 flex" onPointerLeave={() => setActive(null)}>
            {columns.map((c) => (
              <li key={c.key} className="h-full min-w-0 flex-1">
                <button
                  type="button"
                  aria-label={`${c.label}: ${c.valueText}`}
                  onPointerEnter={() => setActive(c.key)}
                  onFocus={() => setActive(c.key)}
                  onBlur={() => setActive(null)}
                  onClick={() => setActive(c.key)}
                  className="flex h-full w-full cursor-default items-end justify-center px-px outline-none focus-visible:bg-[#243B8F]/10"
                >
                  <span
                    className={`block w-full max-w-6 rounded-t ${active === c.key ? "bg-[#5b74c4]" : "bg-[#243B8F]"}`}
                    style={{ height: `${(c.value / max) * 100}%` }}
                  />
                </button>
              </li>
            ))}
          </ul>
          {shown ? (
            <div
              className={`pointer-events-none absolute bottom-full z-10 mb-1 whitespace-nowrap rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs shadow-md ${
                centre < 25 ? "" : centre > 75 ? "-translate-x-full" : "-translate-x-1/2"
              }`}
              style={{ left: `${centre}%` }}
            >
              <span className="block font-semibold text-slate-900">{shown.valueText}</span>
              <span className="text-slate-600">{shown.label}</span>
            </div>
          ) : null}
        </div>
      </div>
      <div className="ml-11 mt-2 flex justify-between text-xs text-slate-500" aria-hidden>
        <span>{columns[0]?.label}</span>
        {columns.length > 1 ? <span>{columns[columns.length - 1].label}</span> : null}
      </div>
    </figure>
  );
}

/** Rows with a thin bar and the value at its end. */
export function BarRows({
  rows,
}: {
  rows: { key: string; label: string; note?: string; share: number; valueText: string }[];
}) {
  return (
    <ul className="space-y-3">
      {rows.map((row) => (
        <li key={row.key}>
          <div className="flex items-baseline justify-between gap-3 text-sm">
            <span className="min-w-0">
              <span className="font-medium text-slate-900">{row.label}</span>
              {row.note ? <span className="block text-xs text-slate-500">{row.note}</span> : null}
            </span>
            <span className="shrink-0 tabular-nums text-slate-700">{row.valueText}</span>
          </div>
          <div className="mt-1.5 h-2 rounded-r bg-[#243B8F]/10" aria-hidden>
            <div className="h-2 rounded-r bg-[#243B8F]" style={{ width: `${row.share * 100}%` }} />
          </div>
        </li>
      ))}
    </ul>
  );
}
