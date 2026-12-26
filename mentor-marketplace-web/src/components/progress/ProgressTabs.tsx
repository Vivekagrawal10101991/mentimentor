import type { ReactNode } from "react";
import { useSearchParams } from "react-router-dom";

/** Tabs kept in the address, so going back from a receipt returns to the same tab. */
export function ProgressTabs({ tabs }: { tabs: { id: string; label: string; content: ReactNode }[] }) {
  const [params, setParams] = useSearchParams();
  const current = tabs.find((t) => t.id === params.get("tab")) ?? tabs[0];
  return (
    <>
      <div role="tablist" className="flex rounded-full bg-slate-200/70 p-1">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            role="tab"
            aria-selected={t.id === current.id}
            onClick={() =>
              setParams(
                (prev) => {
                  prev.set("tab", t.id);
                  return prev;
                },
                { replace: true }
              )
            }
            className={`flex-1 rounded-full px-3 py-2 text-sm font-medium transition ${
              t.id === current.id ? "bg-white text-[#243B8F] shadow-sm" : "text-slate-600"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>
      <div role="tabpanel">{current.content}</div>
    </>
  );
}
