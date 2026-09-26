import { ReactNode } from "react";

export type AdminColumn<T> = {
  key: string;
  header: string;
  sticky?: boolean;
  className?: string;
  render: (row: T) => ReactNode;
};

export function AdminDataTable<T extends { id?: string }>({
  columns,
  rows,
  loading,
  empty,
  rowKey,
  onRowClick,
}: {
  columns: AdminColumn<T>[];
  rows: T[];
  loading?: boolean;
  empty?: ReactNode;
  rowKey?: (row: T, index: number) => string;
  onRowClick?: (row: T) => void;
}) {
  if (loading) {
    return (
      <div className="rounded-lg border border-[var(--admin-border)] bg-white p-8 text-center text-sm text-zinc-500">
        Loading…
      </div>
    );
  }

  if (rows.length === 0) {
    return (
      <div className="rounded-lg border border-[var(--admin-border)] bg-white">
        {empty}
      </div>
    );
  }

  return (
    <div className="overflow-x-auto rounded-lg border border-[var(--admin-border)] bg-white">
      <table className="min-w-full border-collapse text-left text-sm">
        <thead>
          <tr className="border-b border-zinc-200 bg-zinc-50 text-xs uppercase tracking-wide text-zinc-500">
            {columns.map((col) => (
              <th
                key={col.key}
                className={[
                  "whitespace-nowrap px-3 py-2.5 font-semibold",
                  col.sticky
                    ? "sticky left-0 z-10 bg-zinc-50 shadow-[1px_0_0_0_#e4e4e7]"
                    : "",
                  col.className ?? "",
                ].join(" ")}
              >
                {col.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, i) => (
            <tr
              key={rowKey?.(row, i) ?? row.id ?? String(i)}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
              className={[
                "border-b border-zinc-100 last:border-0",
                onRowClick
                  ? "cursor-pointer hover:bg-zinc-50"
                  : "",
              ].join(" ")}
            >
              {columns.map((col) => (
                <td
                  key={col.key}
                  className={[
                    "px-3 py-2.5 text-zinc-800",
                    col.sticky
                      ? "sticky left-0 z-[1] bg-white shadow-[1px_0_0_0_#e4e4e7]"
                      : "",
                    col.className ?? "",
                  ].join(" ")}
                >
                  {col.render(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
