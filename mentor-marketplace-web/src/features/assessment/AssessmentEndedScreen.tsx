import { motion } from "motion/react";
import { Button } from "@/components/ui/button";
import type { AssessmentAttempt, AssessmentTerminationReason } from "./types";
import { terminationReasonLabel } from "./types";

type Props = {
  attempt: AssessmentAttempt | null;
  kind: "terminated" | "expired";
  assessmentName: string;
  onBack: () => void;
  reasonOverride?: AssessmentTerminationReason | null;
};

export function AssessmentEndedScreen({
  attempt,
  kind,
  assessmentName,
  onBack,
  reasonOverride,
}: Props) {
  const remaining = attempt?.attemptsRemaining ?? 0;
  const attemptNumber = attempt?.attemptNumber ?? 1;
  const max = attempt?.maxAttempts ?? 2;
  const reason = reasonOverride ?? attempt?.terminationReason;

  return (
    <motion.div
      initial={{ opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0 }}
      className="py-8 space-y-6"
    >
      <div>
        <h1
          className="text-3xl font-bold text-foreground mb-3"
          style={{ fontFamily: "var(--font-display)" }}
        >
          {kind === "expired" ? "Time's up" : "Your assessment was closed"}
        </h1>
        <p className="text-muted-foreground leading-relaxed">
          {kind === "expired"
            ? `The timer ended for your ${assessmentName.toLowerCase()}.`
            : reason === "FULLSCREEN_EXIT"
              ? "You left full-screen mode, so this attempt has ended."
              : reason === "TAB_EXIT"
                ? "You left the assessment tab more than once, so this attempt has ended."
                : reason === "USER_CANCELLED"
                  ? "You left the assessment, so this attempt has ended."
                  : "This attempt has ended."}
        </p>
      </div>

      <div className="bg-white rounded-2xl border border-border p-5 space-y-3">
        <p className="text-sm font-semibold text-foreground">
          Attempt {attemptNumber} of {max} — {kind === "expired" ? "Expired" : "Terminated"}
        </p>
        {kind === "terminated" && (
          <p className="text-sm text-muted-foreground">
            Reason: {terminationReasonLabel(reason)}
          </p>
        )}
        <p className="text-sm text-muted-foreground">
          {remaining > 0
            ? `You have ${remaining} attempt${remaining === 1 ? "" : "s"} remaining.`
            : "You have used both attempts."}
        </p>
      </div>

      <Button onClick={onBack} className="w-full h-12 bg-primary hover:bg-primary/90 text-white font-semibold">
        Back to Assessments
      </Button>
    </motion.div>
  );
}

type LeaveProps = {
  open: boolean;
  onStay: () => void;
  onLeave: () => void;
};

export function LeaveAssessmentDialog({ open, onStay, onLeave }: LeaveProps) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4">
      <div className="bg-white rounded-2xl border border-border p-6 max-w-md w-full space-y-4 shadow-lg">
        <h2
          className="text-xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          Leave assessment?
        </h2>
        <p className="text-sm text-muted-foreground">
          Your current attempt will end if you leave.
        </p>
        <div className="flex gap-3">
          <Button variant="outline" className="flex-1" onClick={onStay}>
            Stay
          </Button>
          <Button
            className="flex-1 bg-primary hover:bg-primary/90 text-white"
            onClick={onLeave}
          >
            Leave assessment
          </Button>
        </div>
      </div>
    </div>
  );
}

type AttentionProps = {
  open: boolean;
  title: string;
  message: string;
  onContinue: () => void;
};

export function AttentionWarningDialog({ open, title, message, onContinue }: AttentionProps) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4">
      <div
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="attention-warning-title"
        className="bg-white rounded-2xl border border-border p-6 max-w-md w-full space-y-4 shadow-lg"
      >
        <h2
          id="attention-warning-title"
          className="text-xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          {title}
        </h2>
        <p className="text-sm text-muted-foreground">{message}</p>
        <Button
          className="w-full bg-primary hover:bg-primary/90 text-white"
          onClick={onContinue}
        >
          I&apos;m looking at the screen
        </Button>
      </div>
    </div>
  );
}
