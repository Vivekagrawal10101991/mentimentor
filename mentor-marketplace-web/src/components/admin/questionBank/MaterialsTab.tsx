import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import axios from "axios";
import { AdminConfirmDialog } from "@/components/admin/AdminConfirmDialog";
import { AdminDataTable, type AdminColumn } from "@/components/admin/AdminDataTable";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminPagination } from "@/components/admin/AdminPagination";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import {
  deleteMaterial,
  fetchBankStatus,
  fetchMaterials,
  openMaterial,
  startAllMaterials,
  startMaterial,
  stopMaterial,
  uploadMaterial,
  type BankStatus,
  type Material,
} from "@/features/questionBank/api";
import { normalizeApiError } from "@/lib/apiError";
import { inputClass, labelClass, plainButton, primaryButton } from "./styles";

const PAGE_SIZE = 20;
const MAX_BYTES = 100 * 1024 * 1024;

const STATUS = {
  WAITING: { label: "Not sorted", tone: "neutral" },
  QUEUED: { label: "Sorting", tone: "info" },
  DONE: { label: "Sorted", tone: "success" },
  FAILED: { label: "Problem", tone: "danger" },
} as const;

type Confirm = {
  title: string;
  message: string;
  label: string;
  danger?: boolean;
  run: () => Promise<void>;
};

const pagesText = (n: number) => `${n.toLocaleString()} page${n === 1 ? "" : "s"}`;

export function MaterialsTab({ onShowQuestions }: { onShowQuestions: (materialId: number) => void }) {
  const [status, setStatus] = useState<BankStatus | null>(null);
  const [rows, setRows] = useState<Material[]>([]);
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<Confirm | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [nextStatus, list] = await Promise.all([
        fetchBankStatus(),
        fetchMaterials(page, PAGE_SIZE),
      ]);
      setStatus(nextStatus);
      setRows(list.content);
      setTotal(list.totalElements);
      setTotalPages(list.totalPages);
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  const sorting = rows.some((r) => r.status === "QUEUED");
  useEffect(() => {
    if (!sorting) return;
    const timer = window.setInterval(() => void load(), 5_000);
    return () => window.clearInterval(timer);
  }, [sorting, load]);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(null);
    try {
      await action();
      await load();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setBusy(false);
      setConfirm(null);
    }
  }

  const columns: AdminColumn<Row>[] = [
    {
      key: "file",
      header: "PDF",
      render: (r) => (
        <button
          type="button"
          className="max-w-[260px] truncate text-left font-medium text-zinc-900 underline-offset-2 hover:underline"
          title={r.m.fileName}
          onClick={() => void run(() => openMaterial(r.m.id))}
        >
          {r.m.fileName}
        </button>
      ),
    },
    {
      key: "for",
      header: "Subject / class",
      render: (r) => [r.m.subject, r.m.grade].filter(Boolean).join(" / ") || "AI decides",
    },
    {
      key: "status",
      header: "Status",
      render: (r) => (
        <div className="space-y-1">
          <AdminStatusBadge status={STATUS[r.m.status].label} tone={STATUS[r.m.status].tone} />
          <p className="text-xs text-zinc-500">
            {r.m.pagesDone > 0 && r.m.status !== "DONE"
              ? `${r.m.pagesDone} of ${pagesText(r.m.pageCount)}`
              : pagesText(r.m.pageCount)}
          </p>
          {r.m.problem && r.m.status === "FAILED" && (
            <p className="max-w-[220px] text-xs text-rose-700">{r.m.problem}</p>
          )}
          {r.m.skippedPages && (
            <p className="max-w-[220px] text-xs text-amber-800">
              Could not read page {r.m.skippedPages}
            </p>
          )}
        </div>
      ),
    },
    {
      key: "questions",
      header: "Questions",
      render: (r) =>
        r.m.questions > 0 ? (
          <button
            type="button"
            className="font-medium text-zinc-900 underline underline-offset-2"
            onClick={() => onShowQuestions(r.m.id)}
          >
            {r.m.questions.toLocaleString()}
          </button>
        ) : (
          "0"
        ),
    },
    {
      key: "actions",
      header: "",
      render: ({ m }) => (
        <div className="flex justify-end gap-2">
          {m.status === "QUEUED" && (
            <button type="button" className={plainButton} disabled={busy} onClick={() => void run(() => stopMaterial(m.id))}>
              Stop
            </button>
          )}
          {(m.status === "WAITING" || m.status === "FAILED") && (
            <button
              type="button"
              className={plainButton}
              disabled={busy || !status?.aiReady}
              onClick={() =>
                setConfirm({
                  title: "Sort questions with AI?",
                  message: `${pagesText(m.pageCount - m.pagesDone)} of ${m.fileName} will be read by the AI. This is charged to your AI account.`,
                  label: "Sort questions",
                  run: () => startMaterial(m.id),
                })
              }
            >
              {m.pagesDone > 0 ? "Continue" : "Sort questions"}
            </button>
          )}
          <button
            type="button"
            className={plainButton}
            disabled={busy}
            onClick={() =>
              setConfirm({
                title: "Delete this PDF?",
                message: `${m.fileName} and its questions that are not approved will be deleted. Approved questions stay in the bank.`,
                label: "Delete",
                danger: true,
                run: () => deleteMaterial(m.id),
              })
            }
          >
            Delete
          </button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      {status && !status.aiReady && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          AI sorting is not switched on yet. You can upload PDFs now for free and sort them later.
        </div>
      )}
      <UploadForm onUploaded={load} />
      {error && (
        <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      {status?.aiReady && status.waitingFiles > 0 && (
        <button
          type="button"
          className={primaryButton}
          disabled={busy}
          onClick={() =>
            setConfirm({
              title: "Sort all PDFs with AI?",
              message: `${status.waitingFiles.toLocaleString()} PDF${status.waitingFiles === 1 ? "" : "s"} with ${pagesText(status.waitingPages)} will be read by the AI. This is charged to your AI account.`,
              label: "Sort all",
              run: startAllMaterials,
            })
          }
        >
          Sort all waiting PDFs ({status.waitingFiles.toLocaleString()})
        </button>
      )}
      <AdminDataTable
        columns={columns}
        rows={rows.map((m) => ({ id: String(m.id), m }))}
        loading={loading}
        empty={<AdminEmptyState title="No PDFs yet" description="Upload textbooks, worksheets or past papers above." />}
      />
      <AdminPagination page={page} totalPages={totalPages} total={total} pageSize={PAGE_SIZE} onPageChange={setPage} />
      <AdminConfirmDialog
        open={confirm !== null}
        title={confirm?.title ?? ""}
        message={confirm?.message ?? ""}
        confirmLabel={confirm?.label}
        danger={confirm?.danger}
        busy={busy}
        onClose={() => setConfirm(null)}
        onConfirm={() => {
          if (confirm) void run(confirm.run);
        }}
      />
    </div>
  );
}

type Row = { id: string; m: Material };

function UploadForm({ onUploaded }: { onUploaded: () => Promise<void> }) {
  const [files, setFiles] = useState<File[]>([]);
  const [subject, setSubject] = useState("");
  const [grade, setGrade] = useState("");
  const [progress, setProgress] = useState<string | null>(null);
  const [result, setResult] = useState<{ done: number; problems: string[] } | null>(null);
  const picker = useRef<HTMLInputElement>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setResult(null);
    const problems: string[] = [];
    const failed: File[] = [];
    let done = 0;
    for (const [i, file] of files.entries()) {
      const label = `Uploading ${i + 1} of ${files.length}: ${file.name}`;
      setProgress(label);
      if (file.size > MAX_BYTES) {
        problems.push(`${file.name}: larger than 100 MB. Split it into smaller PDFs.`);
        continue;
      }
      try {
        await uploadMaterial(file, subject, grade, (percent) => setProgress(`${label} (${percent}%)`));
        done++;
      } catch (e) {
        problems.push(`${file.name}: ${normalizeApiError(e)}`);
        // No answer means a connection problem, so keep the file ready for another try.
        if (axios.isAxiosError(e) && !e.response) failed.push(file);
      }
    }
    setProgress(null);
    setResult({ done, problems });
    setFiles(failed);
    if (picker.current) picker.current.value = "";
    await onUploaded();
  }

  const uploading = progress !== null;
  return (
    <form onSubmit={submit} className="space-y-3 rounded-lg border border-[var(--admin-border)] bg-white p-4">
      <div className="grid gap-3 sm:grid-cols-3">
        <label>
          <span className={labelClass}>PDF files (you can choose many)</span>
          <input
            ref={picker}
            type="file"
            accept="application/pdf,.pdf"
            multiple
            disabled={uploading}
            onChange={(e) => setFiles(Array.from(e.target.files ?? []))}
            className="block w-full text-sm text-zinc-700 file:mr-3 file:rounded-md file:border-0 file:bg-zinc-100 file:px-3 file:py-2 file:text-sm file:font-medium"
          />
        </label>
        <label>
          <span className={labelClass}>Subject (blank if mixed)</span>
          <input className={inputClass} value={subject} maxLength={120} disabled={uploading} placeholder="Physics" onChange={(e) => setSubject(e.target.value)} />
        </label>
        <label>
          <span className={labelClass}>Class or exam (blank if mixed)</span>
          <input className={inputClass} value={grade} maxLength={120} disabled={uploading} placeholder="Class 10" onChange={(e) => setGrade(e.target.value)} />
        </label>
      </div>
      <div className="flex flex-wrap items-center gap-3">
        <button type="submit" className={primaryButton} disabled={uploading || files.length === 0}>
          {files.length > 1 ? `Upload ${files.length} PDFs` : "Upload PDF"}
        </button>
        {progress && (
          <p className="text-sm text-zinc-600" aria-live="polite">
            {progress}. Keep this page open.
          </p>
        )}
        {result && !progress && result.done > 0 && (
          <p className="text-sm text-emerald-700" aria-live="polite">
            {result.done} uploaded.
          </p>
        )}
      </div>
      {result && result.problems.length > 0 && (
        <ul role="alert" className="space-y-1 text-sm text-rose-700">
          {result.problems.map((p) => (
            <li key={p}>{p}</li>
          ))}
        </ul>
      )}
    </form>
  );
}
