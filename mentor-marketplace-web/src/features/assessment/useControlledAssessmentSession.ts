import { useCallback, useEffect, useRef, useState } from "react";
import { normalizeApiError } from "@/lib/apiError";
import {
  confirmAssessmentQuizEntered,
  fetchAssessmentSummary,
  recordAssessmentIntegrityEvent,
  saveAssessmentAnswers,
  startAssessmentAttempt,
  submitAssessmentAttempt,
  terminateAssessmentAttempt,
} from "./api";
import type {
  AssessmentAttempt,
  AssessmentIntegrityEventType,
  AssessmentSessionSummary,
  AssessmentTerminationReason,
  AssessmentType,
} from "./types";
import { useAssessmentCamera } from "./useAssessmentCamera";
import {
  exitFullscreenSafe,
  useAssessmentFullscreen,
} from "./useAssessmentFullscreen";
import { useAssessmentEnvironmentGuard } from "./useAssessmentEnvironmentGuard";
import { useAssessmentAttentionMonitor } from "./useAssessmentAttentionMonitor";
import { useServerTimer } from "./useServerTimer";
import {
  attentionWarningMessage,
  type AttentionWarningKind,
} from "./attentionMonitor";

type EndKind = "terminated" | "expired";

type Options = {
  type: AssessmentType;
  enabled: boolean;
  quizActive: boolean;
  onEnterQuiz: (attempt: AssessmentAttempt) => void;
  onEnded: (attempt: AssessmentAttempt, kind: EndKind) => void;
  onSubmitted: (attempt: AssessmentAttempt) => void;
};

/**
 * Shared controller for academic + pedagogy controlled assessments.
 * Backend remains source of truth for attempts, timing, and status.
 */
export function useControlledAssessmentSession(options: Options) {
  const { type, enabled, quizActive, onEnterQuiz, onEnded, onSubmitted } = options;
  const [summary, setSummary] = useState<AssessmentSessionSummary | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(false);
  const [attempt, setAttempt] = useState<AssessmentAttempt | null>(null);
  const [starting, setStarting] = useState(false);
  const [startError, setStartError] = useState<string | null>(null);
  const [leaveDialogOpen, setLeaveDialogOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [attentionAlert, setAttentionAlert] = useState<{
    title: string;
    message: string;
  } | null>(null);

  const closingRef = useRef(false);
  const attemptRef = useRef<AssessmentAttempt | null>(null);
  const onEndedRef = useRef(onEnded);
  const onEnterQuizRef = useRef(onEnterQuiz);
  const onSubmittedRef = useRef(onSubmitted);
  attemptRef.current = attempt;
  onEndedRef.current = onEnded;
  onEnterQuizRef.current = onEnterQuiz;
  onSubmittedRef.current = onSubmitted;

  const camera = useAssessmentCamera();

  const cleanupMedia = useCallback(async () => {
    camera.stop();
    await exitFullscreenSafe();
  }, [camera]);

  const terminateRef = useRef<(reason: AssessmentTerminationReason) => void>(() => undefined);

  const fullscreen = useAssessmentFullscreen(() => {
    terminateRef.current("FULLSCREEN_EXIT");
  });

  const terminate = useCallback(
    async (reason: AssessmentTerminationReason) => {
      const current = attemptRef.current;
      if (!current || closingRef.current) return;
      closingRef.current = true;
      try {
        const updated = await terminateAssessmentAttempt(current.attemptId, reason);
        setAttempt(updated);
        // Server may reject premature TIME_EXPIRED (client timer race) — stay in quiz.
        if (updated.status === "ACTIVE") {
          return;
        }
        fullscreen.setActive(false);
        await cleanupMedia();
        setAttentionAlert(null);
        if (updated.status === "VOIDED") {
          setStartError(
            "The test didn't start properly, so this attempt was not counted. You can try again when ready."
          );
        }
        const kind: EndKind = updated.status === "VOIDED"
          ? "terminated"
          : updated.status === "EXPIRED" || reason === "TIME_EXPIRED"
            ? "expired"
            : "terminated";
        onEndedRef.current(updated, kind);
      } catch {
        fullscreen.setActive(false);
        await cleanupMedia();
        onEndedRef.current(
          {
            ...current,
            status: reason === "TIME_EXPIRED" ? "EXPIRED" : "TERMINATED",
            terminationReason: reason,
          },
          reason === "TIME_EXPIRED" ? "expired" : "terminated"
        );
      } finally {
        closingRef.current = false;
      }
    },
    [cleanupMedia, fullscreen]
  );

  terminateRef.current = (reason) => {
    void terminate(reason);
  };

  const reportIntegrity = useCallback(
    async (
      eventType: AssessmentIntegrityEventType,
      extras?: { durationMs?: number; timestamp?: string }
    ) => {
      const current = attemptRef.current;
      if (!current || current.status !== "ACTIVE") return;
      try {
        await recordAssessmentIntegrityEvent(current.attemptId, {
          eventType,
          timestamp: extras?.timestamp ?? new Date().toISOString(),
          durationMs: extras?.durationMs,
        });
      } catch {
        // Non-blocking — integrity is best-effort telemetry for admin review.
      }
    },
    []
  );

  const env = useAssessmentEnvironmentGuard({
    enabled: quizActive && !!attempt,
    onSecondTabExit: () => {
      void terminate("TAB_EXIT");
    },
    onVisibilityWarning: () => {
      void reportIntegrity("VISIBILITY_CHANGE");
    },
  });

  useAssessmentAttentionMonitor({
    enabled: quizActive && !!attempt,
    stream: camera.stream,
    onWarning: (event) => {
      void reportIntegrity(event.eventType, {
        durationMs: event.durationMs,
        timestamp: event.timestamp,
      });
      const kind = event.eventType as AttentionWarningKind;
      setAttentionAlert({
        title:
          kind === "FACE_NOT_DETECTED"
            ? "Face not visible"
            : kind === "HEAD_TURN"
              ? "Please face the screen"
              : "Please look at the screen",
        message: attentionWarningMessage(kind),
      });
    },
  });

  const timer = useServerTimer(
    quizActive ? attempt?.expiresAt : null,
    quizActive ? attempt?.serverNow : null
  );

  useEffect(() => {
    if (!quizActive || !attempt || !timer.expired || closingRef.current) return;
    void terminate("TIME_EXPIRED");
  }, [quizActive, attempt, timer.expired, terminate]);

  // Confirm quiz entry only after the quiz UI is mounted — until then, abandon/expire voids the attempt.
  useEffect(() => {
    if (!quizActive || !attempt?.attemptId || attempt.quizEnteredAt) return;
    let cancelled = false;
    void confirmAssessmentQuizEntered(attempt.attemptId)
      .then((updated) => {
        if (!cancelled) setAttempt(updated);
      })
      .catch(() => {
        // Non-fatal; answers save will also stamp quizEnteredAt server-side.
      });
    return () => {
      cancelled = true;
    };
  }, [quizActive, attempt?.attemptId, attempt?.quizEnteredAt]);

  const refreshSummary = useCallback(async () => {
    if (!enabled) return null;
    setSummaryLoading(true);
    try {
      const data = await fetchAssessmentSummary(type);
      setSummary(data);
      return data;
    } catch {
      return null;
    } finally {
      setSummaryLoading(false);
    }
  }, [enabled, type]);

  useEffect(() => {
    if (enabled) void refreshSummary();
  }, [enabled, refreshSummary]);

  useEffect(() => {
    if (enabled) void camera.request();
    // eslint-disable-next-line react-hooks/exhaustive-deps -- request when preflight opens
  }, [enabled]);

  const start = useCallback(async () => {
    setStarting(true);
    setStartError(null);
    try {
      if (!camera.ready) {
        const ok = await camera.request();
        if (!ok) {
          setStartError("Camera access is required to take this assessment.");
          return;
        }
      }
      const entered = await fullscreen.enter();
      if (!entered) {
        setStartError(
          fullscreen.error || "Full-screen mode is required to start this assessment."
        );
        return;
      }
      // Arm exit detection before creating the attempt so a failed handoff can void setup.
      fullscreen.setActive(true);
      const started = await startAssessmentAttempt(type);
      setAttempt(started);
      onEnterQuizRef.current(started);
    } catch (err) {
      fullscreen.setActive(false);
      await exitFullscreenSafe();
      setStartError(normalizeApiError(err) || "Could not start assessment.");
    } finally {
      setStarting(false);
    }
  }, [camera, fullscreen, type]);

  const resumeActive = useCallback(
    async (active: AssessmentAttempt) => {
      setAttempt(active);
      if (!camera.ready) await camera.request();
      const entered = await fullscreen.enter();
      if (!entered) {
        setStartError(
          fullscreen.error || "Full-screen mode is required to resume this assessment."
        );
        return false;
      }
      fullscreen.setActive(true);
      onEnterQuizRef.current(active);
      return true;
    },
    [camera, fullscreen]
  );

  const submit = useCallback(
    async (payload: { score: number; rating: number; answersJson?: string }) => {
      const current = attemptRef.current;
      if (!current || closingRef.current) return;
      closingRef.current = true;
      setBusy(true);
      fullscreen.setActive(false);
      try {
        const updated = await submitAssessmentAttempt(current.attemptId, payload);
        setAttempt(updated);
        setAttentionAlert(null);
        await cleanupMedia();
        onSubmittedRef.current(updated);
      } finally {
        closingRef.current = false;
        setBusy(false);
      }
    },
    [cleanupMedia, fullscreen]
  );

  const persistAnswers = useCallback(async (answersJson: string) => {
    const current = attemptRef.current;
    if (!current || current.status !== "ACTIVE") return;
    try {
      await saveAssessmentAnswers(current.attemptId, answersJson);
    } catch {
      // Non-blocking — answers also live in React state during the session.
    }
  }, []);

  const requestLeave = useCallback(() => setLeaveDialogOpen(true), []);
  const stay = useCallback(() => setLeaveDialogOpen(false), []);
  const confirmLeave = useCallback(async () => {
    setLeaveDialogOpen(false);
    await terminate("USER_CANCELLED");
  }, [terminate]);
  const dismissAttentionAlert = useCallback(() => setAttentionAlert(null), []);

  return {
    summary,
    summaryLoading,
    refreshSummary,
    attempt,
    setAttempt,
    camera,
    starting,
    startError,
    setStartError,
    start,
    resumeActive,
    submit,
    persistAnswers,
    terminate,
    timer,
    env,
    leaveDialogOpen,
    requestLeave,
    stay,
    confirmLeave,
    attentionAlert,
    dismissAttentionAlert,
    busy,
    fullscreen,
  };
}
