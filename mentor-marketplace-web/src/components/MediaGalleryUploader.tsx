import { useCallback, useEffect, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { normalizeApiError } from "@/lib/apiError";
import { apiBaseUrl } from "@/config/env";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import { AlertCircle, GripVertical, ImagePlus, Loader2, Trash2, X } from "lucide-react";

export type WorkItemMeta = {
  id: string;
  mediaKind: string;
  contentType?: string | null;
  originalFilename?: string | null;
  sizeBytes: number;
  caption?: string | null;
  displayOrder: number;
  createdAt?: string | null;
  contentPath: string;
};

type Props = {
  className?: string;
  onChange?: (items: WorkItemMeta[]) => void;
  maxItems?: number;
};

const MAX_IMAGE_BYTES = 15 * 1024 * 1024;
const ACCEPT = "image/jpeg,image/png,image/webp,image/gif,.jpg,.jpeg,.png,.webp,.gif";

function previewUrlFor(path: string): string {
  const base = apiBaseUrl?.replace(/\/$/, "") ?? "";
  return `${base}${path.startsWith("/") ? path : `/${path}`}`;
}

export function MediaGalleryUploader({ className = "", onChange, maxItems = 12 }: Props) {
  const [items, setItems] = useState<WorkItemMeta[]>([]);
  const [previews, setPreviews] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [dragId, setDragId] = useState<string | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const blobUrlsRef = useRef<string[]>([]);
  const onChangeRef = useRef(onChange);
  onChangeRef.current = onChange;

  const publish = useCallback((next: WorkItemMeta[]) => {
    setItems(next);
    onChangeRef.current?.(next);
  }, []);

  const loadPreview = useCallback(async (item: WorkItemMeta) => {
    try {
      const { data } = await httpClient.get<Blob>(item.contentPath, {
        responseType: "blob",
        timeout: 60_000,
      });
      const url = URL.createObjectURL(data);
      blobUrlsRef.current.push(url);
      setPreviews((prev) => ({ ...prev, [item.id]: url }));
    } catch {
      setPreviews((prev) => ({ ...prev, [item.id]: previewUrlFor(item.contentPath) }));
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setLoading(true);
      try {
        const { data } = await httpClient.get<{ mentorId: string; items: WorkItemMeta[] }>(
          endpoints.mentorsMeWork
        );
        if (cancelled) return;
        const list = data?.items ?? [];
        publish(list);
        for (const item of list) {
          void loadPreview(item);
        }
      } catch {
        if (!cancelled) {
          // Keep parent counts intact on load failure — don't publish [].
          setItems([]);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
      for (const url of blobUrlsRef.current) URL.revokeObjectURL(url);
      blobUrlsRef.current = [];
    };
    // Load once on mount — onChange is read via ref to avoid refetch loops.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function uploadFiles(files: FileList | File[]) {
    const list = Array.from(files);
    if (!list.length) return;
    setError(null);
    setUploading(true);
    try {
      let next = [...items];
      for (const file of list) {
        if (next.length >= maxItems) {
          setError(`You can upload up to ${maxItems} images.`);
          break;
        }
        if (!file.type.startsWith("image/") && !/\.(jpe?g|png|webp|gif)$/i.test(file.name)) {
          setError("Only image files are supported (JPG, PNG, WebP, GIF).");
          continue;
        }
        if (file.size > MAX_IMAGE_BYTES) {
          setError("Each image must be 15 MB or smaller.");
          continue;
        }
        const form = new FormData();
        form.append("file", file);
        const { data } = await httpClient.post<WorkItemMeta>(endpoints.mentorsMeWork, form, {
          timeout: 120_000,
        });
        next = [...next, data];
        publish(next);
        void loadPreview(data);
      }
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setUploading(false);
      if (inputRef.current) inputRef.current.value = "";
    }
  }

  async function removeItem(id: string) {
    setError(null);
    try {
      await httpClient.delete(endpoints.mentorsMeWorkItem(id));
      const next = items.filter((i) => i.id !== id);
      publish(next);
      setPreviews((prev) => {
        const copy = { ...prev };
        delete copy[id];
        return copy;
      });
    } catch (err) {
      setError(normalizeApiError(err));
    }
  }

  async function persistOrder(next: WorkItemMeta[]) {
    publish(next);
    try {
      const { data } = await httpClient.put<{ mentorId: string; items: WorkItemMeta[] }>(
        endpoints.mentorsMeWorkOrder,
        { orderedIds: next.map((i) => i.id) }
      );
      publish(data?.items ?? next);
    } catch (err) {
      setError(normalizeApiError(err));
    }
  }

  function onDropReorder(targetId: string) {
    if (!dragId || dragId === targetId) {
      setDragId(null);
      return;
    }
    const from = items.findIndex((i) => i.id === dragId);
    const to = items.findIndex((i) => i.id === targetId);
    if (from < 0 || to < 0) {
      setDragId(null);
      return;
    }
    const next = [...items];
    const [moved] = next.splice(from, 1);
    next.splice(to, 0, moved);
    setDragId(null);
    void persistOrder(next.map((item, idx) => ({ ...item, displayOrder: idx })));
  }

  return (
    <div className={`space-y-3 ${className}`}>
      <input
        ref={inputRef}
        type="file"
        accept={ACCEPT}
        multiple
        className="sr-only"
        onChange={(e) => {
          if (e.target.files) void uploadFiles(e.target.files);
        }}
      />

      {loading ? (
        <div className="flex items-center gap-2 text-sm text-muted-foreground py-6 justify-center">
          <Loader2 className="w-4 h-4 animate-spin" />
          Loading your work…
        </div>
      ) : (
        <>
          {items.length > 0 ? (
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3">
              {items.map((item) => (
                <div
                  key={item.id}
                  draggable
                  onDragStart={() => setDragId(item.id)}
                  onDragOver={(e) => e.preventDefault()}
                  onDrop={() => onDropReorder(item.id)}
                  className="relative group aspect-square rounded-xl overflow-hidden border border-border bg-muted"
                >
                  {previews[item.id] ? (
                    <img
                      src={previews[item.id]}
                      alt={item.caption || item.originalFilename || "Work sample"}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <div className="h-full w-full flex items-center justify-center text-muted-foreground text-xs">
                      Loading…
                    </div>
                  )}
                  <div className="absolute inset-x-0 top-0 flex items-center justify-between p-1.5 opacity-0 group-hover:opacity-100 transition-opacity bg-gradient-to-b from-black/50 to-transparent">
                    <span className="inline-flex items-center rounded bg-black/40 p-1 text-white">
                      <GripVertical className="w-3.5 h-3.5" />
                    </span>
                    <button
                      type="button"
                      onClick={() => void removeItem(item.id)}
                      className="rounded bg-black/40 p-1 text-white hover:bg-rose-600"
                      aria-label="Remove image"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          ) : null}

          {items.length < maxItems ? (
            <button
              type="button"
              disabled={uploading}
              onClick={() => inputRef.current?.click()}
              onDragOver={(e) => {
                e.preventDefault();
                e.stopPropagation();
              }}
              onDrop={(e) => {
                e.preventDefault();
                e.stopPropagation();
                if (e.dataTransfer.files?.length) void uploadFiles(e.dataTransfer.files);
              }}
              className="w-full border-2 border-dashed border-border rounded-2xl p-8 text-center hover:border-accent hover:bg-accent/5 transition-all disabled:opacity-60"
            >
              {uploading ? (
                <Loader2 className="w-8 h-8 text-accent mx-auto mb-2 animate-spin" />
              ) : (
                <ImagePlus className="w-8 h-8 text-accent mx-auto mb-2" />
              )}
              <p className="font-semibold text-foreground mb-1">
                {uploading ? "Uploading…" : "Add work images"}
              </p>
              <p className="text-sm text-muted-foreground">
                JPG, PNG, WebP or GIF · up to 15 MB each · {items.length}/{maxItems}
              </p>
            </button>
          ) : null}
        </>
      )}

      {error ? (
        <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-800">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <div className="flex-1">
            {error}
            <Button
              type="button"
              size="sm"
              className="h-auto p-0 ml-2 text-rose-800 bg-transparent border-0"
              onClick={() => setError(null)}
            >
              <X className="w-3.5 h-3.5" />
            </Button>
          </div>
        </div>
      ) : null}

      {!getStoredAccessToken() ? (
        <p className="text-xs text-muted-foreground">Sign in to save your work samples.</p>
      ) : null}
    </div>
  );
}
