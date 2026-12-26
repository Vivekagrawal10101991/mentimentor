import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import {
  ArrowRight,
  GraduationCap,
  Home,
  LayoutDashboard,
  LogOut,
  Pencil,
  Settings,
  Sparkles,
  Upload,
} from "lucide-react";
import { AiTutorCard } from "@/components/AiTutorCard";
import { AppBottomNav } from "@/components/AppBottomNav";
import { DeleteAccountSection } from "@/components/DeleteAccountSection";
import { ProgressCard } from "@/components/ProgressCard";
import { QuizCard } from "@/components/QuizCard";
import { ONBOARDING_CATEGORIES } from "@/constants/onboardingCategories";
import { normalizeApiError } from "@/lib/apiError";
import { clearStoredSession, getStoredAccessToken, getStoredRoles } from "@/lib/sessionUser";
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

function isUnauthorized(error: unknown): boolean {
  if (typeof error !== "object" || error === null || !("response" in error)) {
    return false;
  }
  const status = (error as { response?: { status?: number } }).response?.status;
  return status === 401;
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
    if (getStoredRoles().some((r) => r === "admin" || r === "super_admin")) {
      navigate("/admin/overview", { replace: true });
      return;
    }
    // Dashboard is the source of truth. Interests are optional and must not
    // surface a page-level auth error when they fail alone.
    let dashboard: UserDashboardResponse;
    try {
      const dashboardRes = await httpClient.get<UserDashboardResponse>(
        endpoints.userDashboard
      );
      dashboard = dashboardRes.data;
    } catch (e) {
      if (isUnauthorized(e)) {
        clearStoredSession();
        navigate("/login", { replace: true });
        return;
      }
      throw e;
    }

    const labels: string[] = [];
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

    try {
      const interestsRes = await httpClient.get<InterestsEnvelope>(
        endpoints.usersMeInterests
      );
      const interestRows = interestsRes.data?.data;
      if (Array.isArray(interestRows)) {
        labels.push(...interestRows.map((interest) => interestLabel(interest)));
      }
    } catch {
      // Optional for the hub — ignore failures.
    }

    setLearningLabels(uniqueLabels(labels));
  }, [navigate]);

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
    <div className="min-h-screen bg-slate-50 pb-24">
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white">
        <div className="px-4 py-4">
          <div className="mb-4 flex items-center justify-between gap-3">
            <div>
              <h1 className="text-2xl font-bold text-[#101A5C]">Profile</h1>
              <p className="text-sm text-slate-600">Learning & teaching</p>
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => navigate("/")}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-50"
              >
                <Home className="h-4 w-4" aria-hidden />
                Home
              </button>
              <button
                type="button"
                onClick={() => {
                  clearStoredSession();
                  navigate("/", { replace: true });
                }}
                className="inline-flex items-center gap-1.5 rounded-full border border-slate-200 bg-white px-3 py-2 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-50"
              >
                <LogOut className="h-4 w-4" aria-hidden />
                Sign out
              </button>
            </div>
          </div>

          <div className="flex rounded-full bg-slate-100 p-1">
            <button
              type="button"
              onClick={() => navigate("/dashboard?mode=learn")}
              className="flex flex-1 items-center justify-center gap-1.5 rounded-full px-4 py-2 text-sm font-medium text-slate-600 transition-all hover:bg-white hover:text-[#243B8F] hover:shadow-sm"
            >
              <LayoutDashboard className="h-4 w-4" aria-hidden />
              Learn dashboard
            </button>
            <button
              type="button"
              onClick={() => navigate("/dashboard?mode=teach")}
              className="flex flex-1 items-center justify-center gap-1.5 rounded-full px-4 py-2 text-sm font-medium text-slate-600 transition-all hover:bg-white hover:text-[#243B8F] hover:shadow-sm"
            >
              <LayoutDashboard className="h-4 w-4" aria-hidden />
              Teach dashboard
            </button>
          </div>
        </div>
      </header>

      <div className="space-y-6 px-4 py-6">
        {loadError && (
          <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            {loadError}
          </div>
        )}

        <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
          <h2 className="mb-3 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
            <GraduationCap className="h-5 w-5 text-[#243B8F]" aria-hidden />
            Learning
          </h2>
          {loading ? (
            <p className="text-sm text-slate-500">Loading your learning interests…</p>
          ) : hasLearningData ? (
            <div className="flex flex-wrap gap-2">
              {learningLabels.map((subject) => (
                <span
                  key={subject}
                  className="rounded-full bg-[#243B8F]/10 px-3 py-1.5 text-sm font-medium text-[#243B8F]"
                >
                  {subject}
                </span>
              ))}
            </div>
          ) : showBecomeMentee ? (
            <div className="rounded-xl border border-dashed border-[#243B8F]/25 bg-[#243B8F]/5 px-4 py-5">
              <p className="mb-1 font-semibold text-[#101A5C]">Become a mentee</p>
              <p className="mb-4 text-sm text-slate-600">
                You haven&apos;t added learning interests or class preferences yet.
                Set up a mentee profile when you&apos;re ready to find mentors.
              </p>
              <button
                type="button"
                disabled
                className="inline-flex cursor-not-allowed items-center gap-2 rounded-xl bg-[#243B8F]/50 px-4 py-2.5 text-sm font-semibold text-white"
                title="Mentee setup flow coming soon"
              >
                Become a mentee
                <Sparkles className="h-4 w-4" aria-hidden />
              </button>
              <p className="mt-2 text-xs text-slate-500">Setup flow coming soon</p>
            </div>
          ) : null}
        </section>

        <ProgressCard />

        <AiTutorCard />

        <QuizCard />

        <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
          <h2 className="mb-3 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
            <Sparkles className="h-5 w-5 text-[#243B8F]" aria-hidden />
            Teaching
          </h2>
          {loading ? (
            <p className="text-sm text-slate-500">Loading your teaching subjects…</p>
          ) : showBecomeMentor ? (
            <div className="rounded-xl border border-dashed border-[#243B8F]/25 bg-[#243B8F]/5 px-4 py-5">
              <p className="mb-1 font-semibold text-[#101A5C]">Become a mentor</p>
              <p className="mb-4 text-sm text-slate-600">{teachingEmptyCopy}</p>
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
                  <p className="mb-1 font-semibold text-amber-900">
                    Finish your mentor profile
                  </p>
                  <p className="mb-3 text-sm text-amber-900/80">
                    You have saved progress. Complete pending assessments or verification
                    before teaching.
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
                      className="rounded-full bg-[#243B8F]/10 px-3 py-1.5 text-sm font-medium text-[#243B8F]"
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
        </section>

        <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
          <h2 className="mb-3 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
            <Settings className="h-5 w-5 text-[#243B8F]" aria-hidden />
            Account
          </h2>
          <Link
            to="/account/details"
            className="mb-4 flex items-center justify-between rounded-xl border border-slate-200 px-4 py-3 text-sm font-medium text-[#101A5C] transition hover:border-[#243B8F]/30 hover:bg-slate-50"
          >
            Name &amp; account details
            <ArrowRight className="h-4 w-4 text-[#243B8F]" aria-hidden />
          </Link>
          <button
            type="button"
            onClick={() => {
              clearStoredSession();
              navigate("/", { replace: true });
            }}
            className="mb-4 flex w-full items-center justify-between rounded-xl border border-slate-200 px-4 py-3 text-sm font-medium text-[#101A5C] transition hover:border-[#243B8F]/30 hover:bg-slate-50"
          >
            <span className="inline-flex items-center gap-2">
              <LogOut className="h-4 w-4 text-[#243B8F]" aria-hidden />
              Sign out
            </span>
            <ArrowRight className="h-4 w-4 text-[#243B8F]" aria-hidden />
          </button>
          <div className="border-t border-slate-100 pt-4">
            <p className="mb-2 text-xs font-medium uppercase tracking-wide text-slate-400">
              Danger zone
            </p>
            <DeleteAccountSection variant="quiet" />
          </div>
        </section>
      </div>

      <AppBottomNav active="profile" />
    </div>
  );
}
