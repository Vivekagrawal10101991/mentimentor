import { useCallback, useEffect, useRef, useState } from "react";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import { AlertCircle, CheckCircle2, Loader2, Upload, X } from "lucide-react";

export type ResumeMeta = {
  mentorId?: string | null;
  hasResume: boolean;
  contentType?: string | null;
  sizeBytes?: number;
  originalFilename?: string | null;
  uploadedAt?: string | null;
  contentPath?: string | null;
};

type Props = {
  className?: string;
  onChange?: (meta: ResumeMeta) => void;
  onSkip?: () => void;
  showSkip?: boolean;
};

const ACCEPT =
  ".pdf,.doc,.docx,application/pdf,application/msword,application/vnd.openxmlformats-officedocument.wordprocessingml.document";
const MAX_BYTES = 10 * 1024 * 1024;

export function ResumeUploader({ className = "", onChange, onSkip, showSkip = true }: Props) {
  const [meta, setMeta] = useState<ResumeMeta | null>(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [skipped, setSkipped] = useState(false);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const onChangeRef = useRef(onChange);
  onChangeRef.current = onChange;

  const publish = useCallback((next: ResumeMeta) => {
    setMeta(next);
    onChangeRef.current?.(next);
  }, []);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setLoading(true);
      try {
        const { data } = await httpClient.get<ResumeMeta>(endpoints.mentorsMeResume);
        if (!cancelled) publish(data ?? { hasResume: false });
      } catch {
        if (!cancelled) publish({ hasResume: false });
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
    // Load once on mount — onChange is read via ref to avoid refetch loops.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function upload(file: File | null) {
    if (!file) return;
    setError(null);
    const okType =
      /pdf|msword|officedocument\.wordprocessingml\.document/i.test(file.type) ||
      /\.(pdf|docx?)$/i.test(file.name);
    if (!okType) {
      setError("Please upload a PDF, DOC, or DOCX file.");
      return;
    }
    if (file.size > MAX_BYTES) {
      setError("Resume must be 10 MB or smaller.");
      return;
    }
    setUploading(true);
    try {
      const form = new FormData();
      form.append("file", file);
      const { data } = await httpClient.post<ResumeMeta>(endpoints.mentorsMeResume, form, {
        timeout: 120_000,
      });
      setSkipped(false);
      publish(data);
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = "";
    }
  }

  async function remove() {
    setError(null);
    try {
      const { data } = await httpClient.delete<ResumeMeta>(endpoints.mentorsMeResume);
      publish(data);
    } catch (err) {
      setError(normalizeApiError(err));
    }
  }

  return (
    <div className={`space-y-3 ${className}`}>
      <input
        ref={inputRef}
        type="file"
        accept={ACCEPT}
        className="sr-only"
        onChange={(e) => void upload(e.target.files?.[0] ?? null)}
      />

      {loading ? (
        <div className="flex items-center gap-2 text-sm text-muted-foreground py-4 justify-center">
          <Loader2 className="w-4 h-4 animate-spin" />
          Checking resume…
        </div>
      ) : meta?.hasResume ? (
        <div className="rounded-xl border border-[#27AE60]/20 bg-[#27AE60]/10 p-4 flex items-start gap-3">
          <CheckCircle2 className="w-5 h-5 text-[#27AE60] shrink-0 mt-0.5" />
          <div className="min-w-0 flex-1">
            <p className="text-sm font-semibold text-foreground truncate">
              {meta.originalFilename || "Resume uploaded"}
            </p>
            <p className="text-xs text-muted-foreground mt-0.5">
              Optional — learners can view this on your showcase after verification.
            </p>
            <div className="mt-2 flex flex-wrap gap-3">
              <button
                type="button"
                className="text-xs font-semibold text-accent underline"
                onClick={() => inputRef.current?.click()}
              >
                Replace
              </button>
              <button
                type="button"
                className="text-xs font-semibold text-rose-700 underline"
                onClick={() => void remove()}
              >
                Remove
              </button>
            </div>
          </div>
        </div>
      ) : (
        <button
          type="button"
          disabled={uploading}
          onClick={() => inputRef.current?.click()}
          className="w-full border-2 border-dashed border-border rounded-2xl p-8 text-center hover:border-accent hover:bg-accent/5 transition-all disabled:opacity-60"
        >
          {uploading ? (
            <Loader2 className="w-8 h-8 text-accent mx-auto mb-2 animate-spin" />
          ) : (
            <Upload className="w-8 h-8 text-accent mx-auto mb-2" />
          )}
          <p className="font-semibold text-foreground mb-1">
            {uploading ? "Uploading…" : "Upload resume"}
          </p>
          <p className="text-sm text-muted-foreground">PDF, DOC or DOCX · up to 10 MB</p>
        </button>
      )}

      {error ? (
        <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <span className="flex-1">{error}</span>
          <button type="button" onClick={() => setError(null)} aria-label="Dismiss">
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      ) : null}

      {!loading && showSkip && !meta?.hasResume ? (
        <>
          <button
            type="button"
            className="w-full text-sm text-muted-foreground hover:text-foreground text-center py-2"
            onClick={() => {
              setSkipped(true);
              onSkip?.();
            }}
          >
            Skip for now
          </button>
          {skipped ? (
            <p className="text-xs text-muted-foreground text-center">
              Resume skipped — you can add one later.
            </p>
          ) : null}
        </>
      ) : null}
    </div>
  );
}
