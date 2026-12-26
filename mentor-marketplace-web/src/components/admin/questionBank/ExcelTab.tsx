import { useRef, useState, type FormEvent } from "react";
import { Download } from "lucide-react";
import { importQuestions, type ImportResult, type ReviewStatus } from "@/features/questionBank/api";
import { normalizeApiError } from "@/lib/apiError";
import { labelClass, plainButton, primaryButton } from "./styles";

const TEMPLATE = "/question-bank-template.xlsx";

const count = (n: number, one: string, many: string) => `${n.toLocaleString()} ${n === 1 ? one : many}`;

export function ExcelTab({
  onImported,
  onShowQuestions,
}: {
  onImported: () => Promise<void>;
  onShowQuestions: (status: ReviewStatus) => void;
}) {
  const [file, setFile] = useState<File | null>(null);
  const [approve, setApprove] = useState(false);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<(ImportResult & { approved: boolean }) | null>(null);
  const [error, setError] = useState<string | null>(null);
  const picker = useRef<HTMLInputElement>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!file) return;
    setBusy(true);
    setError(null);
    setResult(null);
    try {
      setResult({ ...(await importQuestions(file, approve)), approved: approve });
      await onImported();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      // The browser refuses to send a file that was changed after it was chosen.
      setFile(null);
      if (picker.current) picker.current.value = "";
      setBusy(false);
    }
  }

  return (
    <div className="space-y-4">
      <section className="rounded-lg border border-[var(--admin-border)] bg-white p-4">
        <h2 className="text-sm font-semibold text-zinc-900">1. Fill in the template</h2>
        <p className="mb-3 mt-1 text-sm text-zinc-600">
          One question per row, with its chapter, difficulty, options and answer. The file has examples inside.
        </p>
        <a href={TEMPLATE} download className={`${plainButton} inline-flex items-center gap-2`}>
          <Download className="h-4 w-4" aria-hidden />
          Download template
        </a>
      </section>
      <form onSubmit={submit} className="space-y-3 rounded-lg border border-[var(--admin-border)] bg-white p-4">
        <h2 className="text-sm font-semibold text-zinc-900">2. Upload it</h2>
        <label className="block">
          <span className={labelClass}>Excel file (.xlsx), up to 5,000 questions</span>
          <input
            ref={picker}
            type="file"
            accept=".xlsx"
            disabled={busy}
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
            className="block w-full text-sm text-zinc-700 file:mr-3 file:rounded-md file:border-0 file:bg-zinc-100 file:px-3 file:py-2 file:text-sm file:font-medium"
          />
        </label>
        <label className="flex items-start gap-2 text-sm text-zinc-700">
          <input
            type="checkbox"
            className="mt-0.5 h-4 w-4"
            checked={approve}
            disabled={busy}
            onChange={(e) => setApprove(e.target.checked)}
          />
          I have checked these questions. Approve them now, so students can get them in quizzes.
        </label>
        <button type="submit" className={primaryButton} disabled={busy || !file}>
          {busy ? "Uploading…" : "Upload questions"}
        </button>
      </form>
      {error && (
        <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {result && (
        <section aria-live="polite" className="space-y-3 rounded-lg border border-[var(--admin-border)] bg-white p-4 text-sm">
          <p className="font-medium text-zinc-900">
            {count(result.added, "question", "questions")} added
            {result.added > 0 && (result.approved ? " and approved" : ", waiting for your review")}.
          </p>
          {result.alreadyInBank > 0 && (
            <p className="text-zinc-600">
              {count(result.alreadyInBank, "repeated question was", "repeated questions were")} left out.
            </p>
          )}
          {result.problems.length > 0 && (
            <div>
              <p className="text-rose-700">
                {count(result.problems.length, "row was", "rows were")} not added. Correct{" "}
                {result.problems.length === 1 ? "it" : "them"} and upload the same file again; questions already
                added won&apos;t be repeated.
              </p>
              <ul className="mt-2 max-h-72 space-y-1 overflow-y-auto text-zinc-700">
                {result.problems.map((p) => (
                  <li key={p.row}>
                    <span className="font-medium">Row {p.row}:</span> {p.problem}.
                  </li>
                ))}
              </ul>
            </div>
          )}
          {result.added > 0 && (
            <button
              type="button"
              className={plainButton}
              onClick={() => onShowQuestions(result.approved ? "APPROVED" : "DRAFT")}
            >
              {result.approved ? "See approved questions" : "Review questions"}
            </button>
          )}
        </section>
      )}
    </div>
  );
}
