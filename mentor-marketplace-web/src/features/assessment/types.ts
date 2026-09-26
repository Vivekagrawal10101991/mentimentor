export type AssessmentType = "KNOWLEDGE" | "PEDAGOGY";

export type AssessmentAttemptStatus =
  | "ACTIVE"
  | "SUBMITTED"
  | "TERMINATED"
  | "EXPIRED"
  | "VOIDED";

export type AssessmentTerminationReason =
  | "FULLSCREEN_EXIT"
  | "TAB_EXIT"
  | "TIME_EXPIRED"
  | "NETWORK_RECOVERY_FAILURE"
  | "USER_CANCELLED"
  | "SETUP_ABANDONED"
  | "OTHER";

export type AssessmentIntegrityEventType =
  | "ATTENTION_WARNING"
  | "FACE_NOT_DETECTED"
  | "HEAD_TURN"
  | "VISIBILITY_CHANGE"
  | "FULLSCREEN_EXIT";

export type AssessmentIntegrityEventPayload = {
  eventType: AssessmentIntegrityEventType;
  timestamp?: string;
  durationMs?: number;
  metadataJson?: string;
};
export type AssessmentAttempt = {
  attemptId: string;
  assessmentType: AssessmentType;
  attemptNumber: number;
  maxAttempts: number;
  attemptsRemaining: number;
  status: AssessmentAttemptStatus;
  startedAt: string;
  expiresAt: string;
  submittedAt?: string | null;
  terminatedAt?: string | null;
  terminationReason?: AssessmentTerminationReason | null;
  durationMinutes: number;
  quizEnteredAt?: string | null;
  score?: number | null;
  rating?: number | null;
  answersJson?: string | null;
  serverNow: string;
};

export type AssessmentSessionSummary = {
  assessmentType: AssessmentType;
  maxAttempts: number;
  attemptsUsed: number;
  attemptsRemaining: number;
  canStart: boolean;
  activeAttempt: AssessmentAttempt | null;
  latestAttempt: AssessmentAttempt | null;
  displayName: string;
  durationMinutes: number;
};

export const ASSESSMENT_CHECKLIST = [
  { id: "timed", label: "I understand the test is timed." },
  { id: "camera", label: "I understand the camera must remain on." },
  { id: "fullscreen", label: "I understand the test runs in full-screen mode." },
  { id: "leaving", label: "I understand leaving the test may terminate my attempt." },
  { id: "attempts", label: "I understand I only have 2 attempts." },
  { id: "ready", label: "I am ready to complete the test without interruption." },
] as const;

export type ChecklistId = (typeof ASSESSMENT_CHECKLIST)[number]["id"];

export function terminationReasonLabel(reason?: AssessmentTerminationReason | null): string {
  switch (reason) {
    case "FULLSCREEN_EXIT":
      return "You left full-screen mode.";
    case "TAB_EXIT":
      return "You left the assessment tab more than once.";
    case "TIME_EXPIRED":
      return "Time ran out.";
    case "USER_CANCELLED":
      return "You left the assessment.";
    case "SETUP_ABANDONED":
      return "The test setup did not complete, so this attempt was not counted.";
    case "NETWORK_RECOVERY_FAILURE":
      return "The assessment could not be recovered after a connection issue.";
    default:
      return "This attempt ended.";
  }
}
