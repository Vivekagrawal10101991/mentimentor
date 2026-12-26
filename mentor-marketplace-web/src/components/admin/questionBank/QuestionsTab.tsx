import { useCallback, useEffect, useState } from "react";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  fetchQuestions,
  openMaterial,
  reviewQuestions,
  type BankQuestion,
  type Place,
  type PlaceCount,
  type QuestionFilter,
  type ReviewStatus,
} from "@/features/questionBank/api";
import { normalizeApiError } from "@/lib/apiError";
import { QuestionEditor } from "./QuestionEditor";
import { inputClass, labelClass, plainButton, primaryButton } from "./styles";

const PAGE_SIZE = 20;
const PLACE_FIELDS: { key: keyof Place; label: string }[] = [
  { key: "subject", label: "Subject" },
  { key: "grade", label: "Class or exam" },
  { key: "chapter", label: "Chapter" },
  { key: "topic", label: "Topic" },
  { key: "subtopic", label: "Subtopic" },
];
const ANY = "*";
const STATUS_LABEL: Record<ReviewStatus, string> = {
  DRAFT: "To review",
  APPROVED: "Approved",
  REJECTED: "Rejected",
};
const TYPE_LABEL = {
  MULTIPLE_CHOICE: "Multiple choice",
  SHORT_ANSWER: "Short answer",
  LONG_ANSWER: "Long answer",
};
const ANSWER_LABEL = { DOCUMENT: "Answer from the PDF", AI: "Answer worked out by AI", ADMIN: "Answer checked by admin" };

/** Names used under the choices made so far, so each list only offers what leads somewhere. */
function choices(places: PlaceCount[], filter: QuestionFilter, field: keyof Place): string[] {
  const before = PLACE_FIELDS.slice(0, PLACE_FIELDS.findIndex((f) => f.key === field));
  const names = places
    .filter((p) => before.every(({ key }) => filter[key] === undefined || filter[key] === p[key]))
    .map((p) => p[field]);
  return [...new Set(names)].sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));
}

export function QuestionsTab({
  filter,
  onFilter,
  places,
  onChanged,
}: {
  filter: QuestionFilter;
  onFilter: (filter: QuestionFilter) => void;
  places: PlaceCount[];
  onChanged: () => Promise<void>;
}) {
  const [rows, setRows] = useState<BankQuestion[]>([]);
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [picked, setPicked] = useState<Set<number>>(new Set());
  const [editing, setEditing] = useState<BankQuestion | null>(null);
  const [search, setSearch] = useState(filter.search ?? "");
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let current = true;
    setLoading(true);
    fetchQuestions(filter, page, PAGE_SIZE)
      .then((data) => {
        if (!current) return;
        // Approving everything on the last page leaves it empty.
        if (data.content.length === 0 && page > 1) {
          setPage(Math.max(1, Math.min(page - 1, data.totalPages)));
          return;
        }
        setRows(data.content);
        setTotal(data.totalElements);
        setTotalPages(data.totalPages);
        setPicked(new Set());
        setError(null);
        setLoading(false);
      })
      .catch((e) => {
        if (!current) return;
        setError(normalizeApiError(e));
        setLoading(false);
      });
    return () => {
      current = false;
    };
  }, [filter, page, reload]);

  const refresh = useCallback(async () => {
    setReload((n) => n + 1);
    await onChanged();
  }, [onChanged]);

  function change(next: QuestionFilter) {
    setPage(1);
    setNotice(null);
    onFilter(next);
  }

  function changePlace(field: keyof Place, value: string) {
    const next = { ...filter };
    // Lower levels belong to the old choice.
    const from = PLACE_FIELDS.findIndex((f) => f.key === field);
    PLACE_FIELDS.slice(from).forEach(({ key }) => delete next[key]);
    if (value !== ANY) next[field] = value.slice(1);
    change(next);
  }

  async function review(ids: number[], status: ReviewStatus) {
    setError(null);
    try {
      const result = await reviewQuestions(ids, status);
      setNotice(
        `${result.changed} moved to "${STATUS_LABEL[status]}".` +
          (result.incomplete > 0
            ? ` ${result.incomplete} not approved because something is missing; see the note on each.`
            : "")
      );
      await refresh();
    } catch (e) {
      setError(normalizeApiError(e));
    }
  }

  function toggle(id: number) {
    const next = new Set(picked);
    if (!next.delete(id)) next.add(id);
    setPicked(next);
  }

  const allPicked = rows.length > 0 && picked.size === rows.length;

  return (
    <div className="space-y-4">
      <div className="grid gap-3 rounded-lg border border-[var(--admin-border)] bg-white p-3 sm:grid-cols-2 lg:grid-cols-4">
        {PLACE_FIELDS.map(({ key, label }) => (
          <label key={key}>
            <span className={labelClass}>{label}</span>
            <select
              className={inputClass}
              value={filter[key] === undefined ? ANY : `=${filter[key]}`}
              onChange={(e) => changePlace(key, e.target.value)}
            >
              <option value={ANY}>All</option>
              {choices(places, filter, key).map((name) => (
                <option key={name} value={`=${name}`}>
                  {name || "Not named"}
                </option>
              ))}
            </select>
          </label>
        ))}
        <label>
          <span className={labelClass}>Difficulty</span>
          <select
            className={inputClass}
            value={filter.difficulty ?? ""}
            onChange={(e) =>
              change({ ...filter, difficulty: (e.target.value || undefined) as QuestionFilter["difficulty"] })
            }
          >
            <option value="">All</option>
            <option value="EASY">Easy</option>
            <option value="MEDIUM">Medium</option>
            <option value="HARD">Hard</option>
          </select>
        </label>
        <label>
          <span className={labelClass}>Review</span>
          <select
            className={inputClass}
            value={filter.status ?? ""}
            onChange={(e) => change({ ...filter, status: (e.target.value || undefined) as QuestionFilter["status"] })}
          >
            <option value="">All</option>
            {Object.entries(STATUS_LABEL).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            change({ ...filter, search: search.trim() || undefined });
          }}
        >
          <label>
            <span className={labelClass}>Words in the question (press Enter)</span>
            <input className={inputClass} value={search} onChange={(e) => setSearch(e.target.value)} />
          </label>
        </form>
      </div>
      {filter.materialId !== undefined && (
        <p className="text-sm text-zinc-600">
          Showing one PDF only.{" "}
          <button
            type="button"
            className="font-medium text-zinc-900 underline underline-offset-2"
            onClick={() => change({ ...filter, materialId: undefined })}
          >
            Show all PDFs
          </button>
        </p>
      )}

      {rows.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <label className="flex items-center gap-2 pr-2 text-sm text-zinc-700">
            <input
              type="checkbox"
              checked={allPicked}
              onChange={() => setPicked(allPicked ? new Set() : new Set(rows.map((r) => r.id)))}
            />
            Select page
          </label>
          <button type="button" className={primaryButton} disabled={picked.size === 0} onClick={() => void review([...picked], "APPROVED")}>
            Approve {picked.size || ""}
          </button>
          <button type="button" className={plainButton} disabled={picked.size === 0} onClick={() => void review([...picked], "REJECTED")}>
            Reject {picked.size || ""}
          </button>
        </div>
      )}
      {notice && (
        <p className="text-sm text-emerald-700" aria-live="polite">
          {notice}
        </p>
      )}
      {error && (
        <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}

      {rows.length === 0 && !error ? (
        <div className="rounded-lg border border-[var(--admin-border)] bg-white">
          <AdminEmptyState
            title={loading ? "Loading…" : "No questions here"}
            description={loading ? undefined : "Add questions from a PDF or Excel, or change the choices above."}
          />
        </div>
      ) : (
        <ul className={`space-y-3 ${loading ? "opacity-60" : ""}`}>
          {rows.map((q) => (
            <QuestionCard
              key={q.id}
              question={q}
              picked={picked.has(q.id)}
              onPick={() => toggle(q.id)}
              onEdit={() => setEditing(q)}
              onOpenPdf={() => {
                if (q.materialId !== null) {
                  openMaterial(q.materialId, q.sourcePage).catch((e) => setError(normalizeApiError(e)));
                }
              }}
            />
          ))}
        </ul>
      )}
      <AdminPagination page={page} totalPages={totalPages} total={total} pageSize={PAGE_SIZE} onPageChange={setPage} />
      {editing && (
        <QuestionEditor
          question={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            setNotice("Question saved.");
            void refresh();
          }}
        />
      )}
    </div>
  );
}

function QuestionCard({
  question: q,
  picked,
  onPick,
  onEdit,
  onOpenPdf,
}: {
  question: BankQuestion;
  picked: boolean;
  onPick: () => void;
  onEdit: () => void;
  onOpenPdf: () => void;
}) {
  return (
    <li className="flex gap-3 rounded-lg border border-[var(--admin-border)] bg-white p-4">
      <input type="checkbox" className="mt-1 h-4 w-4" checked={picked} onChange={onPick} aria-label="Select question" />
      <div className="min-w-0 flex-1 space-y-2 text-sm">
        <div className="flex flex-wrap items-center gap-2">
          <AdminStatusBadge
            status={STATUS_LABEL[q.status]}
            tone={q.status === "APPROVED" ? "success" : q.status === "REJECTED" ? "danger" : "warn"}
          />
          <span className="text-xs text-zinc-500">
            {q.difficulty.toLowerCase()} · {TYPE_LABEL[q.type]}
          </span>
        </div>
        <p className="text-xs text-zinc-500">
          {[q.subject, q.grade, q.chapter, q.topic, q.subtopic].filter(Boolean).join(" › ")}
        </p>
        <p className="whitespace-pre-wrap break-words font-medium text-zinc-900">{q.text}</p>
        {q.options.length > 0 && (
          <ol className="space-y-1">
            {q.options.map((option, i) => {
              const right = q.correctOptions.includes(i);
              return (
                <li key={i} className={right ? "font-medium text-emerald-800" : "text-zinc-700"}>
                  {String.fromCharCode(65 + i)}. {option} {right && "(correct)"}
                </li>
              );
            })}
          </ol>
        )}
        {q.answer && (
          <p className="whitespace-pre-wrap break-words text-zinc-800">
            <span className="font-medium">Answer:</span> {q.answer}
          </p>
        )}
        {q.explanation && <p className="whitespace-pre-wrap break-words text-zinc-600">{q.explanation}</p>}
        <p className={`text-xs ${q.answerSource === "AI" ? "text-amber-800" : "text-zinc-500"}`}>
          {ANSWER_LABEL[q.answerSource]}
        </p>
        {q.missingForApproval && q.status !== "REJECTED" && (
          <p className="text-xs text-rose-700">Can't be approved yet: {q.missingForApproval}.</p>
        )}
        <div className="flex flex-wrap gap-2 pt-1">
          <button type="button" className={plainButton} onClick={onEdit}>
            Edit
          </button>
          {q.materialId !== null && (
            <button type="button" className={plainButton} onClick={onOpenPdf}>
              See PDF page {q.sourcePage}
            </button>
          )}
        </div>
      </div>
    </li>
  );
}
