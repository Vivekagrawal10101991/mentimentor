import { useCallback, useEffect, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { normalizeApiError } from "@/lib/apiError";
import {
  MAX_INTRO_VIDEO_BYTES,
  MAX_RECORDING_SECONDS,
  extensionForMime,
  formatBytes,
  formatTimer,
  pickRecorderMimeType,
  probeVideoDuration,
  validateVideoFile,
} from "@/lib/videoUpload";
import { endpoints, httpClient } from "@/services/api";
import { AlertCircle, CheckCircle2, Film, Loader2, Upload, Video } from "lucide-react";

export type IntroVideoMeta = {
  mentorId?: string | null;
  hasIntroVideo: boolean;
  contentType?: string | null;
  sizeBytes?: number;
  uploadedAt?: string | null;
  playbackPath?: string | null;
};

type Mode = "idle" | "record" | "upload" | "saved";
type RecordPhase = "preview" | "recording" | "review";

type Props = {
  /** When true, load existing intro video on mount. */
  loadExisting?: boolean;
  className?: string;
  onUploaded?: (meta: IntroVideoMeta) => void;
  /** Fires whenever known intro-video presence changes (including initial load). */
  onStatusChange?: (meta: IntroVideoMeta) => void;
};

function stopTracks(stream: MediaStream | null) {
  if (!stream) return;
  for (const track of stream.getTracks()) {
    try {
      track.stop();
    } catch {
      /* ignore */
    }
  }
}

export function VideoUploader({
  loadExisting = true,
  className = "",
  onUploaded,
  onStatusChange,
}: Props) {
  const [mode, setMode] = useState<Mode>("idle");
  const [recordPhase, setRecordPhase] = useState<RecordPhase>("preview");
  const [error, setError] = useState<string | null>(null);
  const [permissionError, setPermissionError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [elapsed, setElapsed] = useState(0);
  const [localBlob, setLocalBlob] = useState<Blob | null>(null);
  const [localName, setLocalName] = useState<string | null>(null);
  const [localPreviewUrl, setLocalPreviewUrl] = useState<string | null>(null);
  const [savedMeta, setSavedMeta] = useState<IntroVideoMeta | null>(null);
  const [savedPreviewUrl, setSavedPreviewUrl] = useState<string | null>(null);
  const [loadingSaved, setLoadingSaved] = useState(false);

  const liveVideoRef = useRef<HTMLVideoElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const recorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<BlobPart[]>([]);
  const timerRef = useRef<number | null>(null);
  const autoStopRef = useRef<number | null>(null);
  const mimeRef = useRef<string | undefined>(undefined);
  const onStatusChangeRef = useRef(onStatusChange);
  const onUploadedRef = useRef(onUploaded);
  onStatusChangeRef.current = onStatusChange;
  onUploadedRef.current = onUploaded;

  const revokeLocalPreview = useCallback(() => {
    setLocalPreviewUrl((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return null;
    });
  }, []);

  const revokeSavedPreview = useCallback(() => {
    setSavedPreviewUrl((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return null;
    });
  }, []);

  const clearTimer = useCallback(() => {
    if (timerRef.current != null) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
    if (autoStopRef.current != null) {
      window.clearTimeout(autoStopRef.current);
      autoStopRef.current = null;
    }
  }, []);

  const releaseCamera = useCallback(() => {
    clearTimer();
    if (recorderRef.current && recorderRef.current.state !== "inactive") {
      try {
        recorderRef.current.stop();
      } catch {
        /* ignore */
      }
    }
    recorderRef.current = null;
    stopTracks(streamRef.current);
    streamRef.current = null;
    if (liveVideoRef.current) {
      liveVideoRef.current.srcObject = null;
    }
  }, [clearTimer]);

  useEffect(() => {
    return () => {
      releaseCamera();
      revokeLocalPreview();
      revokeSavedPreview();
    };
  }, [releaseCamera, revokeLocalPreview, revokeSavedPreview]);

  const fetchSavedPreview = useCallback(async () => {
    try {
      const { data } = await httpClient.get<Blob>(endpoints.mentorsMeIntroVideoContent, {
        responseType: "blob",
        timeout: 120_000,
      });
      const url = URL.createObjectURL(data);
      setSavedPreviewUrl((prev) => {
        if (prev) URL.revokeObjectURL(prev);
        return url;
      });
    } catch {
      setSavedPreviewUrl(null);
    }
  }, []);

  useEffect(() => {
    if (!loadExisting) return;
    let cancelled = false;
    (async () => {
      setLoadingSaved(true);
      try {
        const { data } = await httpClient.get<IntroVideoMeta>(endpoints.mentorsMeIntroVideo);
        if (cancelled) return;
        if (data?.hasIntroVideo) {
          setSavedMeta(data);
          setMode("saved");
          onStatusChangeRef.current?.(data);
          await fetchSavedPreview();
        } else {
          onStatusChangeRef.current?.({ hasIntroVideo: false });
        }
      } catch {
        /* no existing video or mentor row yet */
      } finally {
        if (!cancelled) setLoadingSaved(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [loadExisting, fetchSavedPreview]);

  useEffect(() => {
    if (mode !== "record" || !streamRef.current || !liveVideoRef.current) return;
    liveVideoRef.current.srcObject = streamRef.current;
    void liveVideoRef.current.play().catch(() => undefined);
  }, [mode, recordPhase]);

  const resetLocalSelection = useCallback(() => {
    setLocalBlob(null);
    setLocalName(null);
    revokeLocalPreview();
    setError(null);
  }, [revokeLocalPreview]);

  const beginRecord = async () => {
    setError(null);
    setPermissionError(null);
    resetLocalSelection();
    releaseCamera();

    if (!navigator.mediaDevices?.getUserMedia) {
      setPermissionError("Camera recording is not supported in this browser.");
      return;
    }
    if (typeof MediaRecorder === "undefined") {
      setPermissionError("Video recording is not supported in this browser. Please upload a video instead.");
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: true,
        video: {
          facingMode: { ideal: "user" },
          width: { ideal: 1280 },
          height: { ideal: 720 },
        },
      });
      streamRef.current = stream;
      mimeRef.current = pickRecorderMimeType();
      setMode("record");
      setRecordPhase("preview");
      setElapsed(0);
    } catch (err) {
      const name = err instanceof DOMException ? err.name : "";
      if (name === "NotAllowedError" || name === "PermissionDeniedError") {
        setPermissionError(
          "Camera or microphone access was denied. Allow access in your browser settings, or upload a video instead."
        );
      } else if (name === "NotFoundError" || name === "DevicesNotFoundError") {
        setPermissionError("No camera or microphone was found on this device.");
      } else {
        setPermissionError("Could not access camera or microphone. Please try again or upload a video.");
      }
    }
  };

  const startRecording = () => {
    const stream = streamRef.current;
    if (!stream) return;
    setError(null);
    chunksRef.current = [];
    setElapsed(0);

    try {
      const options = mimeRef.current ? { mimeType: mimeRef.current } : undefined;
      const recorder = options ? new MediaRecorder(stream, options) : new MediaRecorder(stream);
      mimeRef.current = recorder.mimeType || mimeRef.current;
      recorderRef.current = recorder;

      recorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) {
          chunksRef.current.push(ev.data);
        }
      };
      recorder.onerror = () => {
        setError("Recording failed. Please try again.");
        clearTimer();
        setRecordPhase("preview");
      };
      recorder.onstop = () => {
        clearTimer();
        const mime = mimeRef.current || "video/webm";
        const blob = new Blob(chunksRef.current, { type: mime });
        chunksRef.current = [];
        stopTracks(streamRef.current);
        streamRef.current = null;
        if (liveVideoRef.current) liveVideoRef.current.srcObject = null;

        if (blob.size <= 0) {
          setError("Recording was empty. Please try again.");
          setRecordPhase("preview");
          return;
        }
        if (blob.size > MAX_INTRO_VIDEO_BYTES) {
          setError(`Recording is too large (max ${formatBytes(MAX_INTRO_VIDEO_BYTES)}). Please try a shorter clip.`);
          setRecordPhase("preview");
          return;
        }

        const url = URL.createObjectURL(blob);
        setLocalBlob(blob);
        setLocalName(`intro-recording${extensionForMime(mime)}`);
        setLocalPreviewUrl((prev) => {
          if (prev) URL.revokeObjectURL(prev);
          return url;
        });
        setRecordPhase("review");
      };

      recorder.start(250);
      setRecordPhase("recording");
      const startedAt = Date.now();
      timerRef.current = window.setInterval(() => {
        setElapsed(Math.floor((Date.now() - startedAt) / 1000));
      }, 250);
      autoStopRef.current = window.setTimeout(() => {
        if (recorderRef.current && recorderRef.current.state === "recording") {
          recorderRef.current.stop();
        }
      }, MAX_RECORDING_SECONDS * 1000);
    } catch {
      setError("Could not start recording. Please try again or upload a video.");
      setRecordPhase("preview");
    }
  };

  const stopRecording = () => {
    if (recorderRef.current && recorderRef.current.state === "recording") {
      recorderRef.current.stop();
    }
  };

  const retake = async () => {
    resetLocalSelection();
    releaseCamera();
    setRecordPhase("preview");
    setElapsed(0);
    await beginRecord();
  };

  const cancelRecord = () => {
    releaseCamera();
    resetLocalSelection();
    setMode(savedMeta?.hasIntroVideo ? "saved" : "idle");
    setRecordPhase("preview");
  };

  const openFilePicker = () => {
    setError(null);
    setPermissionError(null);
    releaseCamera();
    fileInputRef.current?.click();
  };

  const onFileChosen = async (file: File | null) => {
    if (!file) return;
    setPermissionError(null);
    const basic = validateVideoFile(file);
    if (!basic.ok) {
      setError(basic.message);
      return;
    }
    const uploadDuration = await probeVideoDuration(file, 180);
    if (!uploadDuration.ok) {
      setError(uploadDuration.message);
      return;
    }

    const url = URL.createObjectURL(file);
    setLocalBlob(file);
    setLocalName(file.name);
    setLocalPreviewUrl((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return url;
    });
    setMode("upload");
    setError(null);
  };

  const replaceLocalUpload = () => {
    resetLocalSelection();
    setMode(savedMeta?.hasIntroVideo ? "saved" : "idle");
    openFilePicker();
  };

  const uploadBlob = async () => {
    if (!localBlob) return;
    setUploading(true);
    setUploadProgress(0);
    setError(null);
    try {
      const form = new FormData();
      const filename = localName || `intro-video${extensionForMime(localBlob.type)}`;
      form.append("file", localBlob, filename);
      const { data } = await httpClient.post<IntroVideoMeta>(endpoints.mentorsMeIntroVideo, form, {
        timeout: 300_000,
        onUploadProgress: (evt) => {
          if (!evt.total) return;
          setUploadProgress(Math.round((evt.loaded / evt.total) * 100));
        },
      });
      setSavedMeta(data);
      setMode("saved");
      resetLocalSelection();
      releaseCamera();
      await fetchSavedPreview();
      onUploadedRef.current?.(data);
      onStatusChangeRef.current?.(data);
    } catch (err) {
      setError(
        normalizeApiError(err).includes("Something went wrong")
          ? "Something went wrong while uploading your video. Please try again."
          : normalizeApiError(err)
      );
    } finally {
      setUploading(false);
      setUploadProgress(0);
    }
  };

  const startReplace = () => {
    setError(null);
    setPermissionError(null);
    resetLocalSelection();
    setMode("idle");
  };

  if (loadingSaved) {
    return (
      <div className={`rounded-2xl border border-border bg-white p-6 ${className}`}>
        <div className="flex items-center gap-2 text-sm text-muted-foreground">
          <Loader2 className="h-4 w-4 animate-spin" />
          Loading introduction video…
        </div>
      </div>
    );
  }

  return (
    <div className={`rounded-2xl border border-border bg-white p-5 sm:p-6 space-y-4 ${className}`}>
      <div>
        <p className="text-xs font-semibold uppercase tracking-wide text-accent mb-1">Introduction</p>
        <h2 className="text-xl font-bold text-foreground" style={{ fontFamily: "var(--font-display)" }}>
          Tell learners a little about yourself
        </h2>
        <p className="mt-1 text-sm text-muted-foreground">
          Help learners get to know you, what you know, and what they can learn from you.
        </p>
      </div>

      <input
        ref={fileInputRef}
        type="file"
        accept="video/mp4,video/webm,video/quicktime,video/x-m4v,.mp4,.webm,.mov,.m4v"
        className="sr-only"
        onChange={(e) => {
          const f = e.target.files?.[0] ?? null;
          e.target.value = "";
          void onFileChosen(f);
        }}
      />

      {permissionError ? (
        <div className="flex gap-2 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2.5 text-sm text-amber-900">
          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
          <p>{permissionError}</p>
        </div>
      ) : null}

      {error ? (
        <div className="flex gap-2 rounded-xl border border-red-200 bg-red-50 px-3 py-2.5 text-sm text-red-800">
          <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
          <p>{error}</p>
        </div>
      ) : null}

      {mode === "saved" && savedMeta?.hasIntroVideo ? (
        <div className="space-y-3">
          <p className="text-sm font-semibold text-foreground">Your introduction video</p>
          {savedPreviewUrl ? (
            <video
              src={savedPreviewUrl}
              controls
              playsInline
              className="w-full max-h-80 rounded-xl bg-black object-contain"
            />
          ) : (
            <div className="flex h-40 items-center justify-center rounded-xl bg-muted/40 text-sm text-muted-foreground">
              Video saved — preview unavailable offline
            </div>
          )}
          <div className="flex items-center gap-2 text-sm font-medium text-[#27AE60]">
            <CheckCircle2 className="h-4 w-4" />
            Video added
            {savedMeta.sizeBytes ? (
              <span className="text-muted-foreground font-normal">· {formatBytes(savedMeta.sizeBytes)}</span>
            ) : null}
          </div>
          <Button
            type="button"
            variant="outline"
            onClick={startReplace}
            disabled={uploading}
            className="w-full"
          >
            Replace video
          </Button>
        </div>
      ) : null}

      {mode === "idle" ? (
        <div className="grid gap-3 sm:grid-cols-2">
          <button
            type="button"
            onClick={() => void beginRecord()}
            className="flex flex-col items-start gap-2 rounded-2xl border-2 border-dashed border-accent/40 bg-accent/5 px-4 py-5 text-left transition hover:border-accent hover:bg-accent/10"
          >
            <Video className="h-5 w-5 text-[#243B8F]" />
            <span className="font-semibold text-foreground">Record a video</span>
            <span className="text-xs text-muted-foreground">Up to {MAX_RECORDING_SECONDS} seconds with your camera</span>
          </button>
          <button
            type="button"
            onClick={openFilePicker}
            className="flex flex-col items-start gap-2 rounded-2xl border-2 border-dashed border-slate-200 bg-slate-50/80 px-4 py-5 text-left transition hover:border-[#243B8F]/40 hover:bg-white"
          >
            <Upload className="h-5 w-5 text-[#243B8F]" />
            <span className="font-semibold text-foreground">Upload a video</span>
            <span className="text-xs text-muted-foreground">MP4, WebM, MOV, M4V · max {formatBytes(MAX_INTRO_VIDEO_BYTES)}</span>
          </button>
        </div>
      ) : null}

      {mode === "record" && recordPhase !== "review" ? (
        <div className="space-y-3">
          <div className="relative overflow-hidden rounded-xl bg-black">
            <video
              ref={liveVideoRef}
              muted
              playsInline
              autoPlay
              className="w-full max-h-80 object-contain"
            />
            {recordPhase === "recording" ? (
              <div className="absolute left-3 top-3 flex items-center gap-2 rounded-full bg-black/70 px-3 py-1 text-xs font-semibold text-white">
                <span className="h-2 w-2 animate-pulse rounded-full bg-red-500" />
                REC {formatTimer(elapsed)} / {formatTimer(MAX_RECORDING_SECONDS)}
              </div>
            ) : null}
          </div>
          <div className="flex flex-col gap-2 sm:flex-row">
            {recordPhase === "preview" ? (
              <>
                <Button
                  type="button"
                  onClick={startRecording}
                  className="flex-1 h-12 bg-primary hover:bg-primary/90 text-white font-semibold"
                >
                  Start Recording
                </Button>
                <Button type="button" variant="outline" onClick={cancelRecord} className="flex-1 h-12">
                  Cancel
                </Button>
              </>
            ) : (
              <Button
                type="button"
                onClick={stopRecording}
                className="w-full h-12 bg-red-600 hover:bg-red-700 text-white font-semibold"
              >
                Stop Recording
              </Button>
            )}
          </div>
        </div>
      ) : null}

      {(mode === "record" && recordPhase === "review") || mode === "upload" ? (
        <div className="space-y-3">
          {localPreviewUrl ? (
            <video
              src={localPreviewUrl}
              controls
              playsInline
              className="w-full max-h-80 rounded-xl bg-black object-contain"
            />
          ) : null}
          {localName ? (
            <div className="flex items-center gap-2 text-sm text-muted-foreground">
              <Film className="h-4 w-4 shrink-0" />
              <span className="truncate">{localName}</span>
              {localBlob ? <span>· {formatBytes(localBlob.size)}</span> : null}
            </div>
          ) : null}

          {uploading ? (
            <div className="space-y-2 rounded-xl border border-border bg-muted/30 px-4 py-3">
              <div className="flex items-center gap-2 text-sm font-medium text-foreground">
                <Loader2 className="h-4 w-4 animate-spin" />
                Uploading…{uploadProgress > 0 ? ` ${uploadProgress}%` : ""}
              </div>
              <div className="h-1.5 overflow-hidden rounded-full bg-border">
                <div
                  className="h-full rounded-full bg-primary transition-all"
                  style={{ width: `${Math.max(uploadProgress, 8)}%` }}
                />
              </div>
            </div>
          ) : (
            <div className="flex flex-col gap-2 sm:flex-row">
              <Button
                type="button"
                variant="outline"
                onClick={() => {
                  if (mode === "record") void retake();
                  else replaceLocalUpload();
                }}
                className="flex-1 h-12"
              >
                {mode === "record" ? "Retake" : "Replace"}
              </Button>
              <Button
                type="button"
                onClick={() => void uploadBlob()}
                className="flex-1 h-12 bg-primary hover:bg-primary/90 text-white font-semibold"
              >
                Use This Video
              </Button>
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
}
