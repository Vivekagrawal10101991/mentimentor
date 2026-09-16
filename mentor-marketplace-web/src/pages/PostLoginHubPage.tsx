import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowRight, GraduationCap, Home, Pencil, Sparkles, Upload } from "lucide-react";
import { ONBOARDING_CATEGORIES } from "@/constants/onboardingCategories";
import { normalizeApiError } from "@/lib/apiError";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type {
  Interest,
  InterestsEnvelope,
  UserDashboardResponse,
} from "@/types";

function interestLabel(interest: Interest): string {
  const category = ONBOARDING_CATEGORIES.find((c) => c.id === interest.categoryId);
  const subcategory = category?.subcategories.find(
    (s) => s.id === interest.subcategoryId
  );
  return (
    subcategory?.label ??
    category?.label ??
    interest.subcategoryId ??
    interest.categoryId
  );
}

function uniqueLabels(values: string[]): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of values) {
    const label = raw.trim();
    if (!label) continue;
    const key = label.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    out.push(label);
  }
  return out;
}

export function PostLoginHubPage() {
  const navigate = useNavigate();
  const [learningLabels, setLearningLabels] = useState<string[]>([]);
  const [teachingLabels, setTeachingLabels] = useState<string[]>([]);
  const [hasMentorProfile, setHasMentorProfile] = useState(false);
  const [mentorOnboardingComplete, setMentorOnboardingComplete] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadHub = useCallback(async () => {
    const [interestsResult, dashboardResult] = await Promise.allSettled([
      httpClient.get<InterestsEnvelope>(endpoints.usersMeInterests),
      httpClient.get<UserDashboardResponse>(endpoints.userDashboard),
    ]);

    const labels: string[] = [];

    if (interestsResult.status === "fulfilled") {
      labels.push(
        ...interestsResult.value.data.data.map((interest) => interestLabel(interest))
      );
    }

    if (dashboardResult.status === "fulfilled") {
      const dashboard = dashboardResult.value.data;
      for (const request of dashboard.mentee?.learningRequests ?? []) {
        labels.push(request.subcategory || request.category);
      }
      const mentor = dashboard.mentor;
      setHasMentorProfile(!!mentor);
      setMentorOnboardingComplete(
        (mentor?.onboardingStatus || "").toUpperCase() === "COMPLETED"
      );
      setTeachingLabels(
        uniqueLabels(
          (mentor?.skillSummaries ?? []).map((skill) => {
            const parts = skill.split("·");
            return (parts[1] ?? parts[0] ?? skill).trim();
          })
        )
      );
    } else {
      setHasMentorProfile(false);
      setMentorOnboardingComplete(false);
      setTeachingLabels([]);
    }

    setLearningLabels(uniqueLabels(labels));

    if (
      interestsResult.status === "rejected" &&
      dashboardResult.status === "rejected"
    ) {
      throw interestsResult.reason ?? dashboardResult.reason;
    }
  }, []);

  useEffect(() => {
    if (!getStoredAccessToken()) {
      navigate("/login", { replace: true });
      return;
    }
    let cancelled = false;
    (async () => {
      setLoading(true);
      setLoadError(null);
      try {
        await loadHub();
      } catch (e) {
        if (!cancelled) {
          setLoadError(normalizeApiError(e));
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [loadHub, navigate]);

  const hasLearningData = learningLabels.length > 0;
  const showBecomeMentee = !loading && !hasLearningData;
  const showBecomeMentor = !loading && !hasMentorProfile;
  const mentorNeedsFinish = hasMentorProfile && !mentorOnboardingComplete;

  const teachingEmptyCopy = useMemo(
    () =>
      showBecomeMentor
        ? "Share what you can teach and start mentoring."
        : "No teaching subjects yet — finish mentor onboarding to list them here.",
    [showBecomeMentor]
  );

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="sticky top-0 z-10 border-b border-slate-200 bg-white px-4 py-4">
        <div className="mx-auto flex w-full max-w-2xl items-center gap-2">
          <button
            type="button"
            onClick={() => navigate("/")}
            className="inline-flex shrink-0 items-center gap-1.5 rounded-lg px-2 py-1.5 text-sm font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900"
          >
            <Home className="h-4 w-4" aria-hidden />
            Home
          </button>
          <h1 className="truncate text-lg font-semibold text-slate-900">Profile</h1>
        </div>
      </header>

      <div className="mx-auto max-w-2xl space-y-6 px-4 py-6">
        {loadError && (
          <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            {loadError}
          </div>
        )}

        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <h2 className="mb-3 font-semibold text-slate-900">Learning</h2>
          {loading ? (
            <p className="text-sm text-slate-500">Loading your learning interests…</p>
          ) : hasLearningData ? (
            <div className="flex flex-wrap gap-2">
              {learningLabels.map((subject) => (
                <span
                  key={subject}
                  className="rounded-full bg-indigo-50 px-3 py-1.5 text-sm font-medium text-indigo-700"
                >
                  {subject}
                </span>
              ))}
            </div>
          ) : showBecomeMentee ? (
            <div className="rounded-xl border border-dashed border-indigo-200 bg-indigo-50/60 px-4 py-5">
              <div className="mb-2 flex items-center gap-2 text-indigo-800">
                <GraduationCap className="h-5 w-5 shrink-0" aria-hidden />
                <p className="font-semibold">Become a mentee</p>
              </div>
              <p className="mb-4 text-sm text-indigo-900/80">
                You haven&apos;t added learning interests or class preferences yet.
                Set up a mentee profile when you&apos;re ready to find mentors.
              </p>
              <button
                type="button"
                disabled
                className="inline-flex cursor-not-allowed items-center gap-2 rounded-xl bg-indigo-600/70 px-4 py-2.5 text-sm font-semibold text-white"
                title="Mentee setup flow coming soon"
              >
                Become a mentee
                <Sparkles className="h-4 w-4" aria-hidden />
              </button>
              <p className="mt-2 text-xs text-indigo-700/70">
                Setup flow coming soon
              </p>
            </div>
          ) : null}

          <h2 className="mb-3 mt-6 font-semibold text-slate-900">Teaching</h2>
          {loading ? (
            <p className="text-sm text-slate-500">Loading your teaching subjects…</p>
          ) : showBecomeMentor ? (
            <div className="rounded-xl border border-dashed border-purple-200 bg-purple-50/60 px-4 py-5">
              <div className="mb-2 flex items-center gap-2 text-purple-900">
                <Sparkles className="h-5 w-5 shrink-0" aria-hidden />
                <p className="font-semibold">Become a mentor</p>
              </div>
              <p className="mb-4 text-sm text-purple-900/80">{teachingEmptyCopy}</p>
              <button
                type="button"
                onClick={() => navigate("/profiles/mentor")}
                className="inline-flex items-center gap-2 rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C]"
              >
                Become a mentor
                <ArrowRight className="h-4 w-4" aria-hidden />
              </button>
            </div>
          ) : (
            <div className="space-y-4">
              {mentorNeedsFinish ? (
                <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-4">
                  <p className="mb-1 font-semibold text-amber-900">Finish your mentor profile</p>
                  <p className="mb-3 text-sm text-amber-900/80">
                    You have saved progress. Complete pending assessments or verification before
                    teaching.
                  </p>
                  <button
                    type="button"
                    onClick={() => navigate("/profiles/mentor?edit=continue")}
                    className="inline-flex items-center gap-2 rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C]"
                  >
                    Finish profile
                    <ArrowRight className="h-4 w-4" aria-hidden />
                  </button>
                </div>
              ) : null}

              {teachingLabels.length > 0 ? (
                <div className="flex flex-wrap gap-2">
                  {teachingLabels.map((subject) => (
                    <span
                      key={subject}
                      className="rounded-full bg-purple-50 px-3 py-1.5 text-sm font-medium text-purple-700"
                    >
                      {subject}
                    </span>
                  ))}
                </div>
              ) : (
                <p className="text-sm text-slate-600">{teachingEmptyCopy}</p>
              )}

              <div className="grid gap-2 sm:grid-cols-2">
                <button
                  type="button"
                  onClick={() => navigate("/profiles/mentor?edit=subjects")}
                  className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-800 transition hover:border-[#243B8F]/40"
                >
                  <Pencil className="h-4 w-4 text-[#243B8F]" aria-hidden />
                  Add subjects
                </button>
                <button
                  type="button"
                  onClick={() => navigate("/profiles/mentor?edit=resume")}
                  className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-800 transition hover:border-[#243B8F]/40"
                >
                  <Upload className="h-4 w-4 text-[#243B8F]" aria-hidden />
                  Re-upload resume
                </button>
              </div>

              <button
                type="button"
                onClick={() => navigate("/profiles/mentor")}
                className="inline-flex items-center gap-2 text-sm font-semibold text-[#243B8F] hover:text-[#101A5C]"
              >
                Open mentor profile
                <ArrowRight className="h-4 w-4" aria-hidden />
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
