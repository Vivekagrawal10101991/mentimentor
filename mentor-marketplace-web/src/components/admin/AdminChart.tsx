import type { AdminChartPoint, AdminChartSeries } from "@/features/admin";

export function AdminChart({
  title,
  series,
  type = "bar",
  height = 180,
}: {
  title?: string;
  series: AdminChartSeries | AdminChartPoint[] | null | undefined;
  type?: "bar" | "line";
  height?: number;
}) {
  const normalized: AdminChartSeries | null = Array.isArray(series)
    ? { key: "series", label: title || "Series", points: series }
    : series ?? null;

  const points = (normalized?.points ?? []).filter(
    (p) => p.value !== null && p.value !== undefined && Number.isFinite(p.value)
  ) as { label: string; value: number }[];

  if (!normalized || points.length === 0) {
    return (
      <div className="rounded-lg border border-[var(--admin-border)] bg-white p-4">
        {title && (
          <h3 className="mb-3 text-sm font-semibold text-zinc-900">{title}</h3>
        )}
        <p className="py-8 text-center text-sm text-zinc-500">
          No chart data available.
        </p>
      </div>
    );
  }

  const max = Math.max(...points.map((p) => p.value), 1);
  const pad = { top: 12, right: 12, bottom: 28, left: 36 };
  const w = Math.max(280, points.length * 48);
  const innerW = w - pad.left - pad.right;
  const innerH = height - pad.top - pad.bottom;
  const gap = innerW / points.length;

  return (
    <div className="rounded-lg border border-[var(--admin-border)] bg-white p-4">
      {title && (
        <h3 className="mb-3 text-sm font-semibold text-zinc-900">{title}</h3>
      )}
      <div className="overflow-x-auto">
        <svg
          width={w}
          height={height}
          viewBox={`0 0 ${w} ${height}`}
          role="img"
          aria-label={title || normalized.label}
        >
          {[0, 0.5, 1].map((t) => {
            const y = pad.top + innerH * (1 - t);
            return (
              <g key={t}>
                <line
                  x1={pad.left}
                  x2={w - pad.right}
                  y1={y}
                  y2={y}
                  stroke="#e4e4e7"
                  strokeWidth={1}
                />
                <text
                  x={pad.left - 6}
                  y={y + 3}
                  textAnchor="end"
                  className="fill-zinc-400"
                  fontSize={10}
                >
                  {Math.round(max * t)}
                </text>
              </g>
            );
          })}

          {type === "bar"
            ? points.map((p, i) => {
                const barW = Math.max(8, gap * 0.55);
                const h = (p.value / max) * innerH;
                const x = pad.left + i * gap + (gap - barW) / 2;
                const y = pad.top + innerH - h;
                return (
                  <g key={`${p.label}-${i}`}>
                    <rect
                      x={x}
                      y={y}
                      width={barW}
                      height={h}
                      rx={2}
                      className="fill-zinc-700"
                    />
                    <text
                      x={x + barW / 2}
                      y={height - 8}
                      textAnchor="middle"
                      className="fill-zinc-500"
                      fontSize={10}
                    >
                      {p.label}
                    </text>
                  </g>
                );
              })
            : (() => {
                const coords = points.map((p, i) => {
                  const x = pad.left + i * gap + gap / 2;
                  const y = pad.top + innerH - (p.value / max) * innerH;
                  return { x, y, ...p };
                });
                const d = coords
                  .map((c, i) => `${i === 0 ? "M" : "L"} ${c.x} ${c.y}`)
                  .join(" ");
                return (
                  <g>
                    <path d={d} fill="none" stroke="#3f3f46" strokeWidth={2} />
                    {coords.map((c, i) => (
                      <g key={`${c.label}-${i}`}>
                        <circle cx={c.x} cy={c.y} r={3} className="fill-zinc-800" />
                        <text
                          x={c.x}
                          y={height - 8}
                          textAnchor="middle"
                          className="fill-zinc-500"
                          fontSize={10}
                        >
                          {c.label}
                        </text>
                      </g>
                    ))}
                  </g>
                );
              })()}
        </svg>
      </div>
    </div>
  );
}
