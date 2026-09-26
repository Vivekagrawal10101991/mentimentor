import { useMemo, useState, type ReactNode } from "react";
import { motion } from "motion/react";
import { Button } from "@/components/ui/button";
import { Camera, Clock, Monitor, AlertCircle } from "lucide-react";
import {
  AssessmentCameraPreview,
  AssessmentSetupError,
} from "./AssessmentCameraPreview";
import { ASSESSMENT_CHECKLIST, type ChecklistId } from "./types";
import type { AssessmentSessionSummary } from "./types";

type CameraControls = {
  stream: MediaStream | null;
  ready: boolean;
  error: string | null;
  requesting: boolean;
  request: () => Promise<boolean>;
};

type Props = {
  summary: AssessmentSessionSummary | null;
  summaryLoading?: boolean;
  title?: string;
  camera: CameraControls;
  onStart: () => Promise<void> | void;
  onDefer?: () => void;
  starting?: boolean;
  startError?: string | null;
};

export function AssessmentPreflight({
  summary,
  summaryLoading,
  title = "Before you begin",
  camera,
  onStart,
  onDefer,
  starting,
  startError,
}: Props) {
  const [checks, setChecks] = useState<Record<ChecklistId, boolean>>(() =>
    Object.fromEntries(ASSESSMENT_CHECKLIST.map((c) => [c.id, false])) as Record<
      ChecklistId,
      boolean
    >
  );
  const [fullscreenError, setFullscreenError] = useState<string | null>(null);

  const allChecked = useMemo(
    () => ASSESSMENT_CHECKLIST.every((c) => checks[c.id]),
    [checks]
  );

  const fullscreenSupported =
    typeof document !== "undefined" &&
    !!(
      document.documentElement.requestFullscreen ||
      (document.documentElement as HTMLElement & { webkitRequestFullscreen?: unknown })
        .webkitRequestFullscreen
    );

  const attemptsRemaining = summary?.attemptsRemaining ?? 2;
  const canStartAttempt =
    (summary?.canStart !== false && attemptsRemaining > 0) || !!summary?.activeAttempt;
  const duration = summary?.durationMinutes ?? 15;
  const displayName = summary?.displayName ?? "Assessment";
  const hasActive = !!summary?.activeAttempt;

  const startEnabled =
    allChecked &&
    camera.ready &&
    fullscreenSupported &&
    canStartAttempt &&
    !starting &&
    !summaryLoading;

  const toggle = (id: ChecklistId) => {
    setChecks((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const handleStart = async () => {
    setFullscreenError(null);
    if (!camera.ready) {
      const ok = await camera.request();
      if (!ok) return;
    }
    if (!fullscreenSupported) {
      setFullscreenError("Full-screen mode is required to start this assessment.");
      return;
    }
    await onStart();
  };

  if (summary && !canStartAttempt && !summary.activeAttempt) {
    return (
      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        className="py-8 space-y-6"
      >
        <h1
          className="text-3xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          No attempts remaining
        </h1>
        <p className="text-muted-foreground">
          You have used both attempts for the {displayName.toLowerCase()}.
        </p>
        {onDefer && (
          <Button variant="outline" onClick={onDefer} className="w-full h-12">
            Back to Assessments
          </Button>
        )}
      </motion.div>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
      className="py-8 space-y-6"
    >
      <div>
        <h1
          className="text-3xl font-bold text-foreground mb-3"
          style={{ fontFamily: "var(--font-display)" }}
        >
          {title}
        </h1>
        <p className="text-muted-foreground leading-relaxed">
          This assessment is timed and can only be attempted twice. Make sure you have a quiet
          place and enough uninterrupted time before you start.
        </p>
      </div>

      {hasActive && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          You have an active attempt in progress. Starting again resumes the same attempt and
          timer — it does not create a new attempt.
        </div>
      )}

      <div className="bg-white rounded-2xl border border-border p-5 space-y-4">
        <Rule
          icon={<Clock className="w-4 h-4 text-primary" />}
          title="Timed assessment"
          lines={[
            `The timer starts as soon as you begin the test (${duration} minutes).`,
            "Once the test starts, the timer cannot be paused.",
          ]}
        />
        <Rule
          icon={<Camera className="w-4 h-4 text-primary" />}
          title="Camera required"
          lines={[
            "Your camera must remain on during the assessment.",
            "You'll need to grant camera permission before starting.",
          ]}
        />
        <Rule
          icon={<Monitor className="w-4 h-4 text-primary" />}
          title="Full-screen test"
          lines={[
            "The assessment runs in full-screen mode.",
            "Leaving full-screen mode, pressing Escape, switching tabs/windows, or leaving the test may terminate the current attempt.",
          ]}
        />
        <Rule
          icon={<AlertCircle className="w-4 h-4 text-primary" />}
          title="2 attempts only"
          lines={[
            "You have 2 attempts for this assessment.",
            "Start only when you're ready to complete the test without interruption.",
            "Once an attempt is started, leaving the test environment may count as a used attempt.",
            "Leaving the assessment tab more than once may end your attempt.",
          ]}
        />
      </div>

      <div className="rounded-xl border border-border bg-secondary/40 px-4 py-3 space-y-1">
        <p className="text-sm font-semibold text-foreground">Your setup</p>
        <p className="text-sm text-muted-foreground">
          Best completed on a laptop or desktop with a stable internet connection, working camera,
          and a quiet environment.
        </p>
        <p className="text-sm text-muted-foreground">
          You can only start when your camera and full-screen mode are ready.
        </p>
        <ul className="text-sm space-y-1 pt-1">
          <li className={camera.ready ? "text-[#27AE60]" : "text-muted-foreground"}>
            {camera.ready ? "✓ Camera ready" : "○ Camera not ready"}
          </li>
          <li className={fullscreenSupported ? "text-[#27AE60]" : "text-amber-700"}>
            {fullscreenSupported ? "✓ Full-screen supported" : "○ Full-screen not supported"}
          </li>
          <li className="text-muted-foreground">
            Attempts remaining: {summaryLoading ? "…" : attemptsRemaining} of{" "}
            {summary?.maxAttempts ?? 2}
          </li>
        </ul>
      </div>

      <div className="flex items-start gap-4">
        <AssessmentCameraPreview stream={camera.stream} />
        <div className="flex-1 space-y-2">
          {camera.ready ? (
            <p className="text-sm font-medium text-[#27AE60]">Camera check ✓</p>
          ) : camera.error ? (
            <AssessmentSetupError
              message={camera.error}
              onRetry={() => void camera.request()}
              busy={camera.requesting}
            />
          ) : (
            <p className="text-sm text-muted-foreground">
              {camera.requesting ? "Checking camera…" : "Waiting for camera permission…"}
            </p>
          )}
        </div>
      </div>

      {(fullscreenError || startError) && (
        <AssessmentSetupError
          message={fullscreenError || startError || ""}
          onRetry={() => {
            setFullscreenError(null);
            void handleStart();
          }}
          busy={starting}
        />
      )}

      <div className="space-y-3">
        {ASSESSMENT_CHECKLIST.map((item) => (
          <label
            key={item.id}
            className="flex items-start gap-3 cursor-pointer rounded-xl border border-border bg-white px-4 py-3"
          >
            <input
              type="checkbox"
              checked={checks[item.id]}
              onChange={() => toggle(item.id)}
              className="mt-1 h-4 w-4 accent-primary"
            />
            <span className="text-sm text-foreground">{item.label}</span>
          </label>
        ))}
      </div>

      <Button
        onClick={() => void handleStart()}
        disabled={!startEnabled}
        className="w-full h-12 bg-primary hover:bg-primary/90 text-white font-semibold disabled:opacity-50"
      >
        {starting ? "Starting…" : hasActive ? "Resume Test" : "Start Test"}
      </Button>

      {onDefer && !hasActive && (
        <button
          type="button"
          onClick={onDefer}
          className="w-full text-sm text-muted-foreground hover:text-foreground text-center"
        >
          I&apos;ll take this later
        </button>
      )}
    </motion.div>
  );
}

function Rule({
  icon,
  title,
  lines,
}: {
  icon: ReactNode;
  title: string;
  lines: string[];
}) {
  return (
    <div className="flex gap-3">
      <div className="w-8 h-8 rounded-lg bg-primary/10 flex items-center justify-center flex-shrink-0">
        {icon}
      </div>
      <div>
        <p className="text-sm font-semibold text-foreground mb-0.5">{title}</p>
        {lines.map((line) => (
          <p key={line} className="text-sm text-muted-foreground">
            {line}
          </p>
        ))}
      </div>
    </div>
  );
}
