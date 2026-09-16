import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { motion } from "motion/react";
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  GraduationCap,
  Pencil,
  Sparkles,
  Upload,
} from "lucide-react";
import { Logo } from "@/components/Logo";
import { ONBOARDING_CATEGORIES } from "@/constants/onboardingCategories";
import { normalizeApiError } from "@/lib/apiError";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type {
  Interest,
  InterestsEnvelope,
  UserDashboardResponse,
  UserProfileEnvelope,
} from "@/types";

const BLUE = "#243B8F";
const DARK = "#101A5C";
const LIME = "#DFFF2F";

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
  const [displayName, setDisplayName] = useState<string | null>(null);
  const [learningLabels, setLearningLabels] = useState<string[]>([]);
  const [teachingLabels, setTeachingLabels] = useState<string[]>([]);
  const [hasMentorProfile, setHasMentorProfile] = useState(false);
  const [mentorOnboardingComplete, setMentorOnboardingComplete] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const loadHub = useCallback(async () => {
    const [profileResult, interestsResult, dashboardResult] = await Promise.allSettled([
      httpClient.get<UserProfileEnvelope>(endpoints.usersMe),
      httpClient.get<InterestsEnvelope>(endpoints.usersMeInterests),
      httpClient.get<UserDashboardResponse>(endpoints.userDashboard),
    ]);

    if (profileResult.status === "fulfilled") {
      const p = profileResult.value.data.data;
      const name = [p.firstName, p.lastName].filter(Boolean).join(" ").trim();
      setDisplayName(name || null);
    }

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
      dashboardResult.status === "rejected" &&
      profileResult.status === "rejected"
    ) {
      throw (
        interestsResult.reason ??
        dashboardResult.reason ??
        profileResult.reason
      );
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
    <div className="min-h-screen bg-[#f6f7f2] font-[Manrope,sans-serif]">
      {/* Top nav */}
      <header className="sticky top-0 z-30 border-b border-black/8 bg-white/95 backdrop-blur-sm">
        <div className="mx-auto flex h-14 w-full max-w-3xl items-center justify-between gap-3 px-4 sm:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <button
              type="button"
              onClick={() => navigate("/")}
              className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-[#101A5C] transition hover:bg-[#101A5C]/5"
              aria-label="Back to home"
            >
              <ArrowLeft className="h-4 w-4" />
            </button>
            <Link to="/" className="shrink-0">
              <Logo className="h-7 w-auto" />
            </Link>
          </div>
          <Link
            to="/dashboard"
            className="text-sm font-semibold text-[#243B8F] transition hover:text-[#101A5C]"
          >
            Dashboard
          </Link>
        </div>
      </header>

      {/* Brand banner */}
      <section
        className="relative overflow-hidden"
        style={{ backgroundColor: BLUE }}
      >
        <div
          className="pointer-events-none absolute inset-0 opacity-[0.06]"
          style={{
            backgroundImage:
              "linear-gradient(rgba(255,255,255,1) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,1) 1px, transparent 1px)",
            backgroundSize: "40px 40px",
          }}
        />
        <div className="relative mx-auto max-w-3xl px-4 py-10 sm:px-6 sm:py-12">
          <motion.div
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
          >
            <p className="mb-3 inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1.5 text-xs font-semibold uppercase tracking-wider text-white/80">
              <span
                className="h-1.5 w-1.5 rounded-full"
                style={{ backgroundColor: LIME }}
              />
              Your mentimentor account
            </p>
            <h1 className="mb-2 text-3xl font-extrabold leading-tight text-white sm:text-4xl">
              {displayName ? (
                <>
                  Hi,{" "}
                  <span style={{ color: LIME }}>
                    {displayName.split(" ")[0]}
                  </span>
                </>
              ) : (
                <>
                  Your{" "}
                  <span style={{ color: LIME }}>profile</span>
                </>
              )}
            </h1>
            <p className="max-w-lg text-base leading-relaxed text-white/70">
              Manage what you want to learn and what you can teach — all in one place.
            </p>
          </motion.div>
        </div>
      </section>

      <div className="mx-auto max-w-3xl space-y-5 px-4 py-6 sm:px-6 sm:py-8">
        {loadError && (
          <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
            {loadError}
          </div>
        )}

        {/* Learning */}
        <motion.section
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.35, delay: 0.05 }}
          className="rounded-3xl border border-[#243B8F]/12 bg-white p-5 shadow-sm sm:p-6"
        >
          <div className="mb-4 flex items-center gap-2">
            <div
              className="flex h-9 w-9 items-center justify-center rounded-xl"
              style={{ backgroundColor: `${BLUE}14` }}
            >
              <GraduationCap className="h-5 w-5" style={{ color: BLUE }} />
            </div>
            <h2 className="text-lg font-bold text-[#101A5C]">Learning</h2>
          </div>

          {loading ? (
            <p className="text-sm text-[#626262]">Loading your learning interests…</p>
          ) : hasLearningData ? (
            <div className="flex flex-wrap gap-2">
              {learningLabels.map((subject) => (
                <span
                  key={subject}
                  className="rounded-full border border-[#243B8F]/15 bg-[#243B8F]/8 px-3 py-1.5 text-sm font-semibold text-[#243B8F]"
                >
                  {subject}
                </span>
              ))}
            </div>
          ) : showBecomeMentee ? (
            <div className="rounded-2xl border border-dashed border-[#243B8F]/25 bg-[#f6f7f2] px-4 py-5">
              <div className="mb-2 flex items-center gap-2 text-[#101A5C]">
                <BookOpen className="h-5 w-5 shrink-0 text-[#243B8F]" aria-hidden />
                <p className="font-bold">Become a mentee</p>
              </div>
              <p className="mb-4 text-sm leading-relaxed text-[#626262]">
                You haven&apos;t added learning interests or class preferences yet.
                Set up a mentee profile when you&apos;re ready to find mentors.
              </p>
              <button
                type="button"
                disabled
                className="inline-flex cursor-not-allowed items-center gap-2 rounded-full bg-[#101A5C]/45 px-5 py-2.5 text-sm font-bold text-white"
                title="Mentee setup flow coming soon"
              >
                Become a mentee
                <Sparkles className="h-4 w-4" aria-hidden />
              </button>
              <p className="mt-2 text-xs font-medium text-[#626262]">
                Setup flow coming soon
              </p>
            </div>
          ) : null}
        </motion.section>

        {/* Teaching */}
        <motion.section
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.35, delay: 0.1 }}
          className="rounded-3xl border border-[#243B8F]/12 bg-white p-5 shadow-sm sm:p-6"
        >
          <div className="mb-4 flex items-center gap-2">
            <div
              className="flex h-9 w-9 items-center justify-center rounded-xl"
              style={{ backgroundColor: `${LIME}55` }}
            >
              <Sparkles className="h-5 w-5" style={{ color: DARK }} />
            </div>
            <h2 className="text-lg font-bold text-[#101A5C]">Teaching</h2>
          </div>

          {loading ? (
            <p className="text-sm text-[#626262]">Loading your teaching subjects…</p>
          ) : showBecomeMentor ? (
            <div className="rounded-2xl border border-dashed border-[#243B8F]/25 bg-[#f6f7f2] px-4 py-5">
              <div className="mb-2 flex items-center gap-2 text-[#101A5C]">
                <Sparkles className="h-5 w-5 shrink-0 text-[#243B8F]" aria-hidden />
                <p className="font-bold">Become a mentor</p>
              </div>
              <p className="mb-4 text-sm leading-relaxed text-[#626262]">
                {teachingEmptyCopy}
              </p>
              <button
                type="button"
                onClick={() => navigate("/profiles/mentor")}
                className="inline-flex items-center gap-2 rounded-full px-5 py-2.5 text-sm font-bold text-[#101A5C] transition hover:brightness-95"
                style={{ backgroundColor: LIME }}
              >
                Become a mentor
                <ArrowRight className="h-4 w-4" aria-hidden />
              </button>
            </div>
          ) : (
            <div className="space-y-4">
              {mentorNeedsFinish ? (
                <div className="rounded-2xl border border-[#DFFF2F]/40 bg-[#101A5C] px-4 py-4 text-white">
                  <p className="mb-1 font-bold">Finish your mentor profile</p>
                  <p className="mb-3 text-sm text-white/70">
                    You have saved progress. Complete pending assessments or verification
                    before teaching.
                  </p>
                  <button
                    type="button"
                    onClick={() => navigate("/profiles/mentor?edit=continue")}
                    className="inline-flex items-center gap-2 rounded-full px-5 py-2.5 text-sm font-bold text-[#101A5C] transition hover:brightness-95"
                    style={{ backgroundColor: LIME }}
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
                      className="rounded-full border border-[#243B8F]/15 bg-[#243B8F]/8 px-3 py-1.5 text-sm font-semibold text-[#243B8F]"
                    >
                      {subject}
                    </span>
                  ))}
                </div>
              ) : (
                <p className="text-sm text-[#626262]">{teachingEmptyCopy}</p>
              )}

              <div className="grid gap-2 sm:grid-cols-2">
                <button
                  type="button"
                  onClick={() => navigate("/profiles/mentor?edit=subjects")}
                  className="inline-flex items-center justify-center gap-2 rounded-full border border-[#243B8F]/20 bg-white px-4 py-2.5 text-sm font-bold text-[#101A5C] transition hover:border-[#243B8F]/40 hover:bg-[#243B8F]/5"
                >
                  <Pencil className="h-4 w-4 text-[#243B8F]" aria-hidden />
                  Add subjects
                </button>
                <button
                  type="button"
                  onClick={() => navigate("/profiles/mentor?edit=resume")}
                  className="inline-flex items-center justify-center gap-2 rounded-full border border-[#243B8F]/20 bg-white px-4 py-2.5 text-sm font-bold text-[#101A5C] transition hover:border-[#243B8F]/40 hover:bg-[#243B8F]/5"
                >
                  <Upload className="h-4 w-4 text-[#243B8F]" aria-hidden />
                  Re-upload resume
                </button>
              </div>

              <button
                type="button"
                onClick={() => navigate("/profiles/mentor")}
                className="inline-flex items-center gap-2 text-sm font-bold text-[#243B8F] transition hover:text-[#101A5C]"
              >
                Open mentor profile
                <ArrowRight className="h-4 w-4" aria-hidden />
              </button>
            </div>
          )}
        </motion.section>

        <p className="pb-4 text-center text-xs text-[#626262]">
          © 2026 mentimentor · Made in India
        </p>
      </div>
    </div>
  );
}
