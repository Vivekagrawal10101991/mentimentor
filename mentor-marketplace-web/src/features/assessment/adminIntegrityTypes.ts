import type { AssessmentType } from "./types";

export type AssessmentIntegrityReviewFlag = "NORMAL" | "REVIEW";

export type AssessmentIntegrityEventAdmin = {
  id: string;
  attemptId: string;
  eventType: string;
  occurredAt: string;
  durationMs?: number | null;
  metadataJson?: string | null;
};

export type AssessmentAttemptIntegrityAdmin = {
  attemptId: string;
  assessmentType: AssessmentType;
  attemptNumber: number;
  status: string;
  score?: number | null;
  rating?: number | null;
  startedAt: string;
  submittedAt?: string | null;
  terminatedAt?: string | null;
  terminationReason?: string | null;
  warningCount: number;
  faceNotDetectedCount: number;
  headTurnCount: number;
  visibilityWarningCount: number;
  fullscreenExitCount: number;
  totalAttentionWarningDurationMs: number;
  firstWarningAt?: string | null;
  lastWarningAt?: string | null;
  integrityReviewFlag: AssessmentIntegrityReviewFlag;
  events: AssessmentIntegrityEventAdmin[];
};

export type AssessmentTypeIntegritySummary = {
  assessmentType: AssessmentType;
  displayName: string;
  latestScore?: number | null;
  bestScore?: number | null;
  attemptsUsed: number;
  totalWarnings: number;
  warningsPerAttempt: number;
  latestAttemptStatus?: string | null;
  attempts: AssessmentAttemptIntegrityAdmin[];
};

export type MentorAssessmentIntegrityResponse = {
  mentorId: string;
  knowledge: AssessmentTypeIntegritySummary;
  pedagogy: AssessmentTypeIntegritySummary;
};

export type AssessmentIntegrityAnalyticsResponse = {
  assessmentTypeFilter?: AssessmentType | null;
  totalAttempts: number;
  averageWarningCount: number;
  averageWarningCountByAttemptSlot1: number;
  averageWarningCountByAttemptSlot2: number;
  zeroWarningAttempts: number;
  oneToTwoWarningAttempts: number;
  threeOrMoreWarningAttempts: number;
  percentZeroWarnings: number;
  percentOneToTwoWarnings: number;
  percentThreeOrMoreWarnings: number;
  warningDistribution: { warningCount: number; attemptCount: number }[];
};
