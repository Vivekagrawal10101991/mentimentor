import { ReactNode } from "react";

export type AdminFilterField = {
  key: string;
  label: string;
  type?: "text" | "select";
  placeholder?: string;
  options?: { value: string; label: string }[];
};

export function AdminFilterBar({
  fields,
  values,
  onChange,
  onSubmit,
  onReset,
  actions,
}: {
  fields: AdminFilterField[];
  values: Record<string, string>;
  onChange: (key: string, value: string) => void;
  onSubmit?: () => void;
  onReset?: () => void;
  actions?: ReactNode;
}) {
  return (
    <div className="flex flex-wrap items-end gap-3 rounded-lg border border-[var(--admin-border)] bg-[var(--admin-surface)] p-3">
      {fields.map((field) => (
        <label key={field.key} className="flex min-w-[140px] flex-col gap-1">
          <span className="text-[11px] font-medium uppercase tracking-wide text-zinc-500">
            {field.label}
          </span>
          {field.type === "select" ? (
            <select
              value={values[field.key] ?? ""}
              onChange={(e) => onChange(field.key, e.target.value)}
              className="h-9 rounded-md border border-zinc-200 bg-white px-2.5 text-sm text-zinc-900 focus:border-zinc-400 focus:outline-none focus:ring-2 focus:ring-zinc-300/40"
            >
              <option value="">All</option>
              {(field.options ?? []).map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          ) : (
            <input
              type="text"
              value={values[field.key] ?? ""}
              onChange={(e) => onChange(field.key, e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") onSubmit?.();
              }}
              placeholder={field.placeholder}
              className="h-9 rounded-md border border-zinc-200 bg-white px-2.5 text-sm text-zinc-900 placeholder:text-zinc-400 focus:border-zinc-400 focus:outline-none focus:ring-2 focus:ring-zinc-300/40"
            />
          )}
        </label>
      ))}
      <div className="flex flex-wrap items-center gap-2 pb-0.5">
        {onSubmit && (
          <button
            type="button"
            onClick={onSubmit}
            className="h-9 rounded-md bg-zinc-900 px-3 text-sm font-medium text-white hover:bg-zinc-800"
          >
            Apply
          </button>
        )}
        {onReset && (
          <button
            type="button"
            onClick={onReset}
            className="h-9 rounded-md border border-zinc-200 bg-white px-3 text-sm font-medium text-zinc-700 hover:bg-zinc-50"
          >
            Reset
          </button>
        )}
        {actions}
      </div>
    </div>
  );
}
