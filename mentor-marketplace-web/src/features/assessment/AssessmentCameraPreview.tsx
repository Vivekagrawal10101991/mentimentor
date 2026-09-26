import { useEffect, useRef } from "react";
import { Button } from "@/components/ui/button";

type Props = {
  stream: MediaStream | null;
  className?: string;
};

/** Local-only camera preview — never records or uploads. */
export function AssessmentCameraPreview({ stream, className }: Props) {
  const videoRef = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    const el = videoRef.current;
    if (!el) return;
    el.srcObject = stream;
    if (stream) {
      void el.play().catch(() => undefined);
    }
    return () => {
      el.srcObject = null;
    };
  }, [stream]);

  return (
    <video
      ref={videoRef}
      muted
      playsInline
      autoPlay
      className={className ?? "w-28 h-20 rounded-lg object-cover bg-black/80 border border-border"}
    />
  );
}

type RetryProps = {
  message: string;
  onRetry: () => void;
  busy?: boolean;
};

export function AssessmentSetupError({ message, onRetry, busy }: RetryProps) {
  return (
    <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 space-y-3">
      <p className="text-sm text-amber-900">{message}</p>
      <Button
        type="button"
        variant="outline"
        onClick={onRetry}
        disabled={busy}
        className="border-amber-300"
      >
        Try Again
      </Button>
    </div>
  );
}
