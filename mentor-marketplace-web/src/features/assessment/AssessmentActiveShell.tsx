import { Button } from "@/components/ui/button";
import { AssessmentCameraPreview } from "./AssessmentCameraPreview";
import type { AssessmentAttempt } from "./types";
import { useServerTimer } from "./useServerTimer";
import type { ReactNode } from "react";

type Props = {
  attempt: AssessmentAttempt;
  assessmentName: string;
  cameraStream: MediaStream | null;
  cameraOn: boolean;
  warning?: string | null;
  onDismissWarning?: () => void;
  onLeaveRequest?: () => void;
  children: ReactNode;
};

export function AssessmentActiveShell({
  attempt,
  assessmentName,
  cameraStream,
  cameraOn,
  warning,
  onDismissWarning,
  onLeaveRequest,
  children,
}: Props) {
  const timer = useServerTimer(attempt.expiresAt, attempt.serverNow);

  return (
    <div className="min-h-screen bg-background flex flex-col">
      <header className="sticky top-0 z-40 border-b border-border bg-white/95 backdrop-blur px-4 py-3">
        <div className="max-w-3xl mx-auto flex items-center justify-between gap-3">
          <div className="min-w-0">
            <p className="text-sm font-semibold text-foreground truncate">{assessmentName}</p>
            <p className="text-xs text-muted-foreground">
              Attempt {attempt.attemptNumber} of {attempt.maxAttempts}
            </p>
          </div>
          <div className="flex items-center gap-4 flex-shrink-0">
            <div className="text-right">
              <p className="text-[10px] uppercase tracking-wide text-muted-foreground">
                Time remaining
              </p>
              <p
                className={`text-lg font-bold tabular-nums ${
                  timer.remainingMs < 60_000 ? "text-red-600" : "text-foreground"
                }`}
                style={{ fontFamily: "var(--font-display)" }}
              >
                {timer.label}
              </p>
            </div>
            <div className="flex items-center gap-2">
              <span
                className={`inline-flex items-center gap-1.5 text-xs font-medium ${
                  cameraOn ? "text-[#27AE60]" : "text-amber-700"
                }`}
              >
                <span
                  className={`w-2 h-2 rounded-full ${
                    cameraOn ? "bg-[#27AE60]" : "bg-amber-500"
                  }`}
                />
                Camera {cameraOn ? "On" : "Off"}
              </span>
              <AssessmentCameraPreview
                stream={cameraStream}
                className="w-14 h-10 rounded-md object-cover bg-black border border-border"
              />
            </div>
            {onLeaveRequest && (
              <Button type="button" variant="outline" size="sm" onClick={onLeaveRequest}>
                Leave
              </Button>
            )}
          </div>
        </div>
      </header>

      {warning && (
        <div className="bg-amber-50 border-b border-amber-200 px-4 py-3">
          <div className="max-w-3xl mx-auto flex items-start justify-between gap-3">
            <div>
              <p className="text-sm font-semibold text-amber-900">You left the assessment window.</p>
              <p className="text-sm text-amber-800">{warning}</p>
            </div>
            {onDismissWarning && (
              <Button type="button" variant="outline" size="sm" onClick={onDismissWarning}>
                Continue
              </Button>
            )}
          </div>
        </div>
      )}

      <div className="flex-1 max-w-2xl mx-auto w-full px-4">{children}</div>
    </div>
  );
}

export function useAssessmentShellTimer(
  attempt: AssessmentAttempt | null
): { expired: boolean; label: string } {
  const timer = useServerTimer(attempt?.expiresAt, attempt?.serverNow);
  return { expired: timer.expired, label: timer.label };
}
