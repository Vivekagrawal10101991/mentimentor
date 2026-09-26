import { useEffect, useState } from "react";
import {
  fetchAdminAssessmentIntegrityAnalytics,
  fetchAdminMentorAssessmentIntegrity,
} from "@/features/assessment";
import type {
  AssessmentIntegrityAnalyticsResponse,
  AssessmentTypeIntegritySummary,
  MentorAssessmentIntegrityResponse,
} from "@/features/assessment";

/** Admin-only. Mentors never see these integrity summaries. */
export function MentorAssessmentIntegrityPanel({ mentorId }: { mentorId: string }) {
  const [data, setData] = useState<MentorAssessmentIntegrityResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setLoading(true);
      setError(null);
      try {
        const res = await fetchAdminMentorAssessmentIntegrity(mentorId);
        if (!cancelled) setData(res);
      } catch {
        if (!cancelled) setError("Could not load assessment integrity data.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [mentorId]);

  return (
    <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4">
      <h3 className="text-sm font-semibold text-slate-900">Assessment Integrity</h3>
      <p className="mt-1 text-xs text-slate-500">
        Internal attention-warning signals for admin review only. These do not change mentor
        pricing, ratings, or eligibility.
      </p>
      {loading && <p className="mt-3 text-sm text-slate-500">Loading…</p>}
      {error && <p className="mt-3 text-sm text-rose-700">{error}</p>}
      {data && (
        <div className="mt-3 space-y-4">
          <IntegrityTypeBlock summary={data.knowledge} />
          <IntegrityTypeBlock summary={data.pedagogy} />
        </div>
      )}
    </div>
  );
}

function IntegrityTypeBlock({ summary }: { summary: AssessmentTypeIntegritySummary }) {
  return (
    <div className="rounded-lg border border-slate-200 bg-white p-3">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <p className="text-sm font-semibold text-slate-900">{summary.displayName}</p>
        <p className="text-xs text-slate-500">
          Attempts used: {summary.attemptsUsed} · Total warnings: {summary.totalWarnings}
          {summary.attemptsUsed > 0
            ? ` · ${summary.warningsPerAttempt.toFixed(1)} / attempt`
            : ""}
        </p>
      </div>
      {summary.attemptsUsed === 0 ? (
        <p className="mt-2 text-sm text-slate-500">No attempts yet.</p>
      ) : (
        <ul className="mt-2 space-y-2">
          {summary.attempts.map((a) => (
            <li key={a.attemptId} className="rounded-md bg-slate-50 px-3 py-2 text-sm text-slate-700">
              <p className="font-medium text-slate-900">
                Attempt {a.attemptNumber}
                {a.integrityReviewFlag === "REVIEW" && (
                  <span className="ml-2 rounded bg-amber-100 px-1.5 py-0.5 text-xs font-medium text-amber-900">
                    Review recommended
                  </span>
                )}
              </p>
              <p className="mt-1 text-xs sm:text-sm">
                Score: {a.score != null ? `${a.score}%` : "—"} · Status: {a.status}
              </p>
              <p className="text-xs sm:text-sm">
                Attention warnings: {a.warningCount} · Face not detected:{" "}
                {a.faceNotDetectedCount} · Head turns: {a.headTurnCount} · Fullscreen exits:{" "}
                {a.fullscreenExitCount} · Tab visibility: {a.visibilityWarningCount}
              </p>
            </li>
          ))}
        </ul>
      )}
      {(summary.latestScore != null || summary.bestScore != null) && (
        <p className="mt-2 text-xs text-slate-500">
          Latest score: {summary.latestScore ?? "—"} · Best score: {summary.bestScore ?? "—"} ·
          Latest status: {summary.latestAttemptStatus ?? "—"}
        </p>
      )}
    </div>
  );
}

export function AssessmentIntegrityAnalyticsPanel() {
  const [data, setData] = useState<AssessmentIntegrityAnalyticsResponse | null>(null);
  const [type, setType] = useState<"KNOWLEDGE" | "PEDAGOGY" | "">("");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      setError(null);
      try {
        const res = await fetchAdminAssessmentIntegrityAnalytics({
          assessmentType: type || undefined,
        });
        if (!cancelled) setData(res);
      } catch {
        if (!cancelled) setError("Could not load integrity analytics.");
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [type]);

  return (
    <section className="mt-10 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <h2 className="text-lg font-semibold text-slate-900">Assessment integrity analytics</h2>
      <p className="mt-1 text-sm text-slate-500">
        Aggregate attention-warning signals for internal analysis. Not used for automatic pricing
        or eligibility decisions.
      </p>
      <div className="mt-3">
        <label className="text-xs font-medium text-slate-600">
          Assessment filter
          <select
            className="ml-2 rounded border border-slate-300 px-2 py-1 text-sm"
            value={type}
            onChange={(e) => setType(e.target.value as "KNOWLEDGE" | "PEDAGOGY" | "")}
          >
            <option value="">All</option>
            <option value="KNOWLEDGE">Academic</option>
            <option value="PEDAGOGY">Pedagogy</option>
          </select>
        </label>
      </div>
      {error && <p className="mt-3 text-sm text-rose-700">{error}</p>}
      {data && (
        <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4 text-sm">
          <Stat label="Attempts" value={String(data.totalAttempts)} />
          <Stat label="Avg warnings" value={data.averageWarningCount.toFixed(2)} />
          <Stat label="0 warnings" value={`${data.percentZeroWarnings.toFixed(1)}%`} />
          <Stat label="1–2 warnings" value={`${data.percentOneToTwoWarnings.toFixed(1)}%`} />
          <Stat label="3+ warnings" value={`${data.percentThreeOrMoreWarnings.toFixed(1)}%`} />
          <Stat
            label="Avg (attempt 1)"
            value={data.averageWarningCountByAttemptSlot1.toFixed(2)}
          />
          <Stat
            label="Avg (attempt 2)"
            value={data.averageWarningCountByAttemptSlot2.toFixed(2)}
          />
        </div>
      )}
      {data && data.warningDistribution.length > 0 && (
        <div className="mt-4">
          <p className="text-xs font-medium text-slate-600 mb-1">Warning count distribution</p>
          <ul className="text-sm text-slate-700 space-y-0.5">
            {data.warningDistribution.map((b) => (
              <li key={b.warningCount}>
                {b.warningCount} warning{b.warningCount === 1 ? "" : "s"}: {b.attemptCount} attempt
                {b.attemptCount === 1 ? "" : "s"}
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-slate-100 bg-slate-50 px-3 py-2">
      <p className="text-xs text-slate-500">{label}</p>
      <p className="text-base font-semibold text-slate-900">{value}</p>
    </div>
  );
}
