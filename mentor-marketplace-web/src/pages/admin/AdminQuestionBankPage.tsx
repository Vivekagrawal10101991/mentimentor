import { useCallback, useEffect, useState } from "react";
import { ExcelTab } from "@/components/admin/questionBank/ExcelTab";
import { MaterialsTab } from "@/components/admin/questionBank/MaterialsTab";
import { PlacesTab } from "@/components/admin/questionBank/PlacesTab";
import { QuestionsTab } from "@/components/admin/questionBank/QuestionsTab";
import { fetchPlaces, type PlaceCount, type QuestionFilter } from "@/features/questionBank/api";
import { normalizeApiError } from "@/lib/apiError";

const TABS = [
  { id: "pdfs", label: "PDFs" },
  { id: "excel", label: "Excel" },
  { id: "questions", label: "Questions" },
  { id: "topics", label: "By chapter & topic" },
] as const;

type TabId = (typeof TABS)[number]["id"];

export function AdminQuestionBankPage() {
  const [tab, setTab] = useState<TabId>("pdfs");
  const [filter, setFilter] = useState<QuestionFilter>({ status: "DRAFT" });
  const [places, setPlaces] = useState<PlaceCount[]>([]);
  const [error, setError] = useState<string | null>(null);

  const loadPlaces = useCallback(async () => {
    try {
      setPlaces(await fetchPlaces());
      setError(null);
    } catch (e) {
      setError(normalizeApiError(e));
    }
  }, []);

  useEffect(() => {
    void loadPlaces();
  }, [loadPlaces, tab]);

  function showQuestions(next: QuestionFilter) {
    setFilter(next);
    setTab("questions");
  }

  const count = (status: string) =>
    places.reduce((sum, p) => (p.status === status ? sum + p.total : sum), 0).toLocaleString();

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Question Bank</h1>
        <p className="text-sm text-zinc-500">
          Add questions from PDFs or Excel, then approve the ones students may see.{" "}
          {count("APPROVED")} approved, {count("DRAFT")} to review.
        </p>
      </div>
      <div role="tablist" className="flex gap-1 overflow-x-auto border-b border-zinc-200">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            role="tab"
            aria-selected={tab === t.id}
            onClick={() => setTab(t.id)}
            className={`-mb-px whitespace-nowrap border-b-2 px-3 py-2 text-sm font-medium ${
              tab === t.id
                ? "border-zinc-900 text-zinc-900"
                : "border-transparent text-zinc-500 hover:text-zinc-800"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>
      {error && (
        <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {tab === "pdfs" && <MaterialsTab onShowQuestions={(materialId) => showQuestions({ materialId })} />}
      {tab === "excel" && (
        <ExcelTab onImported={loadPlaces} onShowQuestions={(status) => showQuestions({ status })} />
      )}
      {tab === "questions" && (
        <QuestionsTab filter={filter} onFilter={setFilter} places={places} onChanged={loadPlaces} />
      )}
      {tab === "topics" && <PlacesTab places={places} onShowQuestions={showQuestions} />}
    </div>
  );
}
