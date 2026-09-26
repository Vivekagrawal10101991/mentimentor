export function AdminUnavailable({
  label = "Not yet available",
  className = "",
}: {
  label?: string;
  className?: string;
}) {
  return (
    <span
      className={`inline-flex items-center rounded border border-dashed border-zinc-300 bg-zinc-50 px-2 py-0.5 text-xs font-medium text-zinc-500 ${className}`}
    >
      {label}
    </span>
  );
}
