/** Client-side helpers for mentor intro / portfolio video uploads. */

export const MAX_INTRO_VIDEO_BYTES = 100 * 1024 * 1024; // 100 MB
export const MAX_RECORDING_SECONDS = 90;

const ALLOWED_EXTENSIONS = new Set([".mp4", ".webm", ".mov", ".m4v"]);
const ALLOWED_MIME_PREFIXES = ["video/mp4", "video/webm", "video/quicktime", "video/x-m4v", "video/m4v"];

export type VideoValidationResult =
  | { ok: true }
  | { ok: false; message: string };

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function formatTimer(totalSeconds: number): string {
  const s = Math.max(0, Math.floor(totalSeconds));
  const m = Math.floor(s / 60);
  const rem = s % 60;
  return `${m}:${rem.toString().padStart(2, "0")}`;
}

function extensionOf(name: string): string | null {
  const i = name.lastIndexOf(".");
  if (i < 0) return null;
  return name.slice(i).toLowerCase();
}

export function validateVideoFile(file: File): VideoValidationResult {
  if (!file) {
    return { ok: false, message: "Please choose a video file." };
  }
  if (file.size <= 0) {
    return { ok: false, message: "That file looks empty. Please choose another video." };
  }
  if (file.size > MAX_INTRO_VIDEO_BYTES) {
    return {
      ok: false,
      message: `Video is too large. Maximum size is ${formatBytes(MAX_INTRO_VIDEO_BYTES)}.`,
    };
  }

  const ext = extensionOf(file.name);
  const mime = (file.type || "").toLowerCase().split(";")[0].trim();
  const mimeOk = !mime || mime.startsWith("video/") || ALLOWED_MIME_PREFIXES.some((p) => mime === p);
  const extOk = ext != null && ALLOWED_EXTENSIONS.has(ext);

  if (!mimeOk && !extOk) {
    return {
      ok: false,
      message: "Unsupported format. Please use MP4, WebM, MOV, or M4V.",
    };
  }
  if (ext && !ALLOWED_EXTENSIONS.has(ext) && mime && !mime.startsWith("video/")) {
    return {
      ok: false,
      message: "Unsupported format. Please use MP4, WebM, MOV, or M4V.",
    };
  }

  return { ok: true };
}

/** Prefer a broadly supported MediaRecorder MIME type. */
export function pickRecorderMimeType(): string | undefined {
  if (typeof MediaRecorder === "undefined" || !MediaRecorder.isTypeSupported) {
    return undefined;
  }
  const candidates = [
    "video/webm;codecs=vp9,opus",
    "video/webm;codecs=vp8,opus",
    "video/webm",
    "video/mp4",
  ];
  return candidates.find((t) => MediaRecorder.isTypeSupported(t));
}

export function extensionForMime(mime: string | undefined): string {
  const base = (mime || "").toLowerCase().split(";")[0].trim();
  if (base.includes("mp4")) return ".mp4";
  if (base.includes("quicktime")) return ".mov";
  if (base.includes("m4v")) return ".m4v";
  return ".webm";
}

/**
 * Best-effort duration check via a temporary object URL.
 * Resolves true when duration is acceptable or cannot be determined.
 */
export function probeVideoDuration(file: Blob, maxSeconds: number): Promise<VideoValidationResult> {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const video = document.createElement("video");
    video.preload = "metadata";
    const cleanup = () => {
      video.removeAttribute("src");
      video.load();
      URL.revokeObjectURL(url);
    };
    video.onloadedmetadata = () => {
      const duration = video.duration;
      cleanup();
      if (Number.isFinite(duration) && duration > maxSeconds + 0.5) {
        resolve({
          ok: false,
          message: `Video is too long. Please keep it under ${maxSeconds} seconds.`,
        });
        return;
      }
      resolve({ ok: true });
    };
    video.onerror = () => {
      cleanup();
      // Cannot read duration — allow upload; server still validates type/size.
      resolve({ ok: true });
    };
    video.src = url;
  });
}
