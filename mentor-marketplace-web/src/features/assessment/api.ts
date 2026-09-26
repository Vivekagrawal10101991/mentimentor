import { endpoints, httpClient } from "@/services/api";
import type {
  AssessmentAttempt,
  AssessmentIntegrityEventPayload,
  AssessmentSessionSummary,
  AssessmentTerminationReason,
  AssessmentType,
} from "./types";
import type {
  AssessmentIntegrityAnalyticsResponse,
  MentorAssessmentIntegrityResponse,
} from "./adminIntegrityTypes";

export async function fetchAssessmentSummary(
  type: AssessmentType
): Promise<AssessmentSessionSummary> {
  const { data } = await httpClient.get<AssessmentSessionSummary>(
    endpoints.mentorAssessmentSummary(type)
  );
  return data;
}

export async function startAssessmentAttempt(
  type: AssessmentType
): Promise<AssessmentAttempt> {
  const { data } = await httpClient.post<AssessmentAttempt>(
    endpoints.mentorAssessmentAttempts(type)
  );
  return data;
}

export async function submitAssessmentAttempt(
  attemptId: string,
  payload: { score: number; rating: number; answersJson?: string }
): Promise<AssessmentAttempt> {
  const { data } = await httpClient.post<AssessmentAttempt>(
    endpoints.mentorAssessmentSubmit(attemptId),
    payload
  );
  return data;
}

export async function terminateAssessmentAttempt(
  attemptId: string,
  reason: AssessmentTerminationReason
): Promise<AssessmentAttempt> {
  const { data } = await httpClient.post<AssessmentAttempt>(
    endpoints.mentorAssessmentTerminate(attemptId),
    { reason }
  );
  return data;
}

export async function saveAssessmentAnswers(
  attemptId: string,
  answersJson: string
): Promise<AssessmentAttempt> {
  const { data } = await httpClient.put<AssessmentAttempt>(
    endpoints.mentorAssessmentAnswers(attemptId),
    { answersJson }
  );
  return data;
}

export async function confirmAssessmentQuizEntered(
  attemptId: string
): Promise<AssessmentAttempt> {
  const { data } = await httpClient.post<AssessmentAttempt>(
    endpoints.mentorAssessmentEnter(attemptId)
  );
  return data;
}

/** Metadata-only integrity event. Never send frames/media. */
export async function recordAssessmentIntegrityEvent(
  attemptId: string,
  payload: AssessmentIntegrityEventPayload
): Promise<void> {
  await httpClient.post(endpoints.mentorAssessmentIntegrityEvents(attemptId), payload);
}

export async function fetchAdminMentorAssessmentIntegrity(
  mentorId: string
): Promise<MentorAssessmentIntegrityResponse> {
  const { data } = await httpClient.get<MentorAssessmentIntegrityResponse>(
    endpoints.adminMentorAssessmentIntegrity(mentorId)
  );
  return data;
}

export async function fetchAdminAssessmentIntegrityAnalytics(params?: {
  assessmentType?: AssessmentType;
  from?: string;
  to?: string;
  mentorId?: string;
}): Promise<AssessmentIntegrityAnalyticsResponse> {
  const { data } = await httpClient.get<AssessmentIntegrityAnalyticsResponse>(
    endpoints.adminAssessmentIntegrityAnalytics,
    { params }
  );
  return data;
}
