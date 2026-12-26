import { useEffect, useMemo, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { AnimatePresence, motion } from "motion/react";
import {
  BookOpen,
  Calendar,
  ChevronRight,
  Clock,
  IndianRupee,
  MapPin,
  Search,
  TrendingUp,
  Users,
  Video,
} from "lucide-react";
import { AiTutorCard } from "@/components/AiTutorCard";
import { AppBottomNav, type AppBottomTab } from "@/components/AppBottomNav";
import { MentorGoogleCalendarPanel } from "@/components/MentorGoogleCalendarPanel";
import { NotificationBell } from "@/components/NotificationBell";
import { ProgressCard } from "@/components/ProgressCard";
import { QuizCard } from "@/components/QuizCard";
import { normalizeApiError } from "@/lib/apiError";
import { clearFindMentorPrefs, saveFindMentorPrefs, setRematchRequestId } from "@/lib/findMentorPrefs";
import { prefsFromExistingRequest } from "@/lib/prefsFromExistingRequest";
import { getStoredAccessToken, getStoredRoles } from "@/lib/sessionUser";
import { hasPortalAdminRole } from "@/lib/sessionExpiry";
import { endpoints, httpClient } from "@/services/api";
import type {
  DashboardLearningRequestSummary,
  LearningRequestResponse,
  UserDashboardResponse,
} from "@/types";

type DashboardMode = "learn" | "teach";

/** Hide internal mentor UUIDs that were historically embedded in schedule notes. */
function formatScheduleNotes(raw: string | null | undefined, fallback = ""): string {
  if (!raw || !raw.trim()) {
    return fallback;
  }
  const cleaned = raw
    .replace(/(?:^|\s*·\s*)Mentor ref:\s*[0-9a-f-]{36}/gi, "")
    .replace(/^\s*·\s*|\s*·\s*$/g, "")
    .replace(/\s*·\s*·\s*/g, " · ")
    .trim();
  return cleaned || fallback;
}

function statusClass(status: string) {
  const normalized = status.toLowerCase();
  if (normalized.includes("confirm") || normalized.includes("complete") || normalized.includes("accept")) {
    return "bg-emerald-100 text-emerald-700";
  }
  if (normalized.includes("await") || normalized.includes("pending")) {
    return "bg-amber-100 text-amber-700";
  }
  return "bg-slate-100 text-slate-700";
}

function isCompletedStatus(status: string) {
  const normalized = status.toLowerCase();
  return (
    normalized.includes("complete") ||
    normalized.includes("ended") ||
    normalized.includes("done")
  );
}

function isUpcomingStatus(status: string) {
  const normalized = status.toLowerCase();
  if (isCompletedStatus(normalized)) return false;
  if (
    normalized.includes("reject") ||
    normalized.includes("cancel") ||
    normalized.includes("fail") ||
    normalized.includes("decline")
  ) {
    return false;
  }
  return true;
}

function formatCountdown(seconds: number | null | undefined) {
  if (seconds == null || seconds < 0) return null;
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

export function DashboardPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [data, setData] = useState<UserDashboardResponse | null>(null);
  const [mentorRequests, setMentorRequests] = useState<LearningRequestResponse[]>([]);
  const [mentorRequestError, setMentorRequestError] = useState<string | null>(
    null
  );
  const [actionRequestId, setActionRequestId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [currentMode, setCurrentMode] = useState<DashboardMode>("learn");
  const [activeTab, setActiveTab] = useState<AppBottomTab>(
    searchParams.get("tab") === "sessions" ? "sessions" : "home"
  );
  const [nowTick, setNowTick] = useState(() => Date.now());

  useEffect(() => {
    const id = window.setInterval(() => setNowTick(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, []);

  function startFreshFindMentor() {
    clearFindMentorPrefs();
    setRematchRequestId(null);
    navigate("/find-mentor");
  }

  async function findMentorsForRequest(session: DashboardLearningRequestSummary) {
    let source: DashboardLearningRequestSummary | LearningRequestResponse = session;
    try {
      const { data } = await httpClient.get<LearningRequestResponse[]>(
        endpoints.requestsMe
      );
      const full = data.find((r) => r.id === session.id);
      if (full) source = full;
    } catch {
      /* use dashboard summary */
    }

    const prefs = prefsFromExistingRequest(source);
    saveFindMentorPrefs(prefs);
    setRematchRequestId(session.id);
    navigate("/find-mentor?step=matches&rematch=1");
  }

  useEffect(() => {
    if (!getStoredAccessToken()) {
      setLoading(false);
      setError("Sign in to view your dashboard.");
      return;
    }
    if (hasPortalAdminRole(getStoredRoles())) {
      navigate("/admin/overview", { replace: true });
      return;
    }
    let cancelled = false;
    Promise.all([
      httpClient.get<UserDashboardResponse>(endpoints.userDashboard),
      httpClient
        .get<LearningRequestResponse[]>(endpoints.requestsMentorIncoming)
        .then((res) => res.data)
        .catch(() => []),
    ])
      .then(([dashboardRes, mentorRequestsRes]) => {
        if (cancelled) return;
        setData(dashboardRes.data);
        setMentorRequests(mentorRequestsRes);
        const modeParam = new URLSearchParams(window.location.search).get("mode");
        if (modeParam === "learn" || modeParam === "teach") {
          setCurrentMode(modeParam);
        } else if (dashboardRes.data.mentor) {
          setCurrentMode("teach");
        }
      })
      .catch((err) => {
        if (!cancelled) setError(normalizeApiError(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
    // Intentionally load once on mount; mode comes from URL separately.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const modeParam = searchParams.get("mode");
    if (modeParam === "learn" || modeParam === "teach") {
      setCurrentMode(modeParam);
    }
    setActiveTab(searchParams.get("tab") === "sessions" ? "sessions" : "home");
  }, [searchParams]);

  const learningRequests = data?.mentee?.learningRequests ?? [];

  const teachUpcoming = useMemo(
    () => mentorRequests.filter((request) => isUpcomingStatus(request.status)),
    [mentorRequests]
  );
  const teachCompleted = useMemo(
    () => mentorRequests.filter((request) => isCompletedStatus(request.status)),
    [mentorRequests]
  );

  const learnUpcoming = useMemo(
    () => learningRequests.filter((request) => isUpcomingStatus(request.status)),
    [learningRequests]
  );
  const learnCompleted = useMemo(
    () => learningRequests.filter((request) => isCompletedStatus(request.status)),
    [learningRequests]
  );

  const historyEntries = useMemo(
    () => (data?.learningHistory ?? []).filter((entry) => entry.trim().length > 0),
    [data?.learningHistory]
  );

  const upcomingSessions = useMemo(
    () => learnUpcoming.slice(0, 2),
    [learnUpcoming]
  );

  function goHomeTab() {
    navigate("/");
  }

  function goSessionsTab() {
    setActiveTab("sessions");
    navigate(
      currentMode === "teach"
        ? "/dashboard?mode=teach&tab=sessions"
        : "/dashboard?mode=learn&tab=sessions",
      { replace: true }
    );
  }

  function remainingFor(request: LearningRequestResponse) {
    if (request.status !== "AWAITING_CONFIRMATION") return null;
    if (request.confirmationExpiresAt) {
      return Math.max(
        0,
        Math.floor(
          (new Date(request.confirmationExpiresAt).getTime() - nowTick) / 1000
        )
      );
    }
    return request.confirmationRemainingSeconds ?? null;
  }

  async function handleMentorRequestDecision(
    requestId: string,
    decision: "accept" | "reject" | "confirm"
  ) {
    if (actionRequestId) return;
    setActionRequestId(requestId);
    setMentorRequestError(null);
    try {
      if (decision === "accept") {
        await httpClient.post(endpoints.requestMentorAccept(requestId));
      } else if (decision === "confirm") {
        await httpClient.post(endpoints.requestMentorConfirm(requestId));
      } else {
        await httpClient.post(endpoints.requestMentorReject(requestId));
      }
      const refreshed = await httpClient.get<LearningRequestResponse[]>(
        endpoints.requestsMentorIncoming
      );
      setMentorRequests(refreshed.data);
      setData((prev) =>
        prev
          ? {
              ...prev,
              mentor: prev.mentor
                ? {
                    ...prev.mentor,
                    requestsReceivedCount: refreshed.data.length,
                  }
                : prev.mentor,
            }
          : prev
      );
    } catch (err) {
      setMentorRequestError(normalizeApiError(err));
    } finally {
      setActionRequestId(null);
    }
  }

  if (loading) {
    return (
      <p className="px-4 py-6 text-sm text-slate-600" aria-live="polite">
        Loading dashboard…
      </p>
    );
  }
  if (error) {
    return (
      <div className="max-w-md space-y-4 px-4 py-6">
        <p className="alert-error">{error}</p>
        <button
          type="button"
          onClick={() => navigate("/login")}
          className="text-sm font-medium text-indigo-600 hover:text-indigo-700"
        >
          Sign in
        </button>
      </div>
    );
  }
  if (!data) {
    return <p className="px-4 py-6 text-slate-600">No dashboard data.</p>;
  }

  return (
    <div className="min-h-screen bg-slate-50 pb-24">
      <header className="sticky top-0 z-40 border-b border-slate-200 bg-white">
        <div className="px-4 py-4">
          <div className="mb-4 flex items-start justify-between gap-3">
            <div>
              <h1 className="text-2xl font-bold text-[#101A5C]">
                {activeTab === "sessions"
                  ? "Sessions"
                  : currentMode === "learn"
                    ? "Learn"
                    : "Teach"}
              </h1>
              <p className="text-sm text-slate-600">
                {activeTab === "sessions"
                  ? "Upcoming and completed classes"
                  : "Welcome back!"}
              </p>
            </div>
            <NotificationBell />
          </div>

          {activeTab === "home" ? (
            <div className="flex rounded-full bg-slate-100 p-1">
              <button
                type="button"
                onClick={() => {
                  setCurrentMode("learn");
                  navigate("/dashboard?mode=learn", { replace: true });
                }}
                className={`flex-1 rounded-full px-4 py-2 text-sm font-medium transition-all ${
                  currentMode === "learn"
                    ? "bg-white text-[#243B8F] shadow-sm"
                    : "text-slate-600"
                }`}
              >
                Learn Mode
              </button>
              <button
                type="button"
                onClick={() => {
                  setCurrentMode("teach");
                  navigate("/dashboard?mode=teach", { replace: true });
                }}
                className={`flex-1 rounded-full px-4 py-2 text-sm font-medium transition-all ${
                  currentMode === "teach"
                    ? "bg-white text-[#243B8F] shadow-sm"
                    : "text-slate-600"
                }`}
              >
                Teach Mode
              </button>
            </div>
          ) : null}
        </div>
      </header>

      <div className="px-4 py-6">
        {activeTab === "sessions" ? (
          <div className="space-y-6">
            <section>
              <h2 className="mb-3 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
                <Calendar className="h-5 w-5 text-[#243B8F]" aria-hidden />
                Upcoming Sessions
              </h2>
              <div className="space-y-3">
                {currentMode === "teach" ? (
                  teachUpcoming.length === 0 ? (
                    <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
                      No upcoming teaching sessions yet.
                    </div>
                  ) : (
                    teachUpcoming.map((session) => (
                      <SessionCard
                        key={session.id}
                        title={`${session.category} · ${session.subcategory}`}
                        subtitle={formatScheduleNotes(session.preferredSchedule, session.scheduleType)}
                        status={session.status}
                        mode={session.mode}
                        meta={session.locationPreference ?? undefined}
                      />
                    ))
                  )
                ) : learnUpcoming.length === 0 ? (
                  <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
                    No upcoming sessions yet.
                  </div>
                ) : (
                  learnUpcoming.map((session) => (
                    <SessionCard
                      key={session.id}
                      title={`${session.category} · ${session.subcategory}`}
                      subtitle={session.scheduleType}
                      status={session.status}
                      mode={session.mode}
                      meta={
                        session.createdAt
                          ? new Date(session.createdAt).toLocaleDateString()
                          : undefined
                      }
                    />
                  ))
                )}
              </div>
            </section>

            <section>
              <h2 className="mb-3 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
                <BookOpen className="h-5 w-5 text-[#243B8F]" aria-hidden />
                Completed Classes
              </h2>
              <div className="space-y-3">
                {currentMode === "teach" ? (
                  teachCompleted.length === 0 && historyEntries.length === 0 ? (
                    <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
                      No completed classes yet.
                    </div>
                  ) : (
                    <>
                      {teachCompleted.map((session) => (
                        <SessionCard
                          key={session.id}
                          title={`${session.category} · ${session.subcategory}`}
                          subtitle={formatScheduleNotes(session.preferredSchedule, session.scheduleType)}
                          status={session.status}
                          mode={session.mode}
                        />
                      ))}
                      {historyEntries.map((entry) => (
                        <div
                          key={entry}
                          className="rounded-2xl border border-[#243B8F]/15 bg-white p-4"
                        >
                          <p className="font-semibold text-[#101A5C]">{entry}</p>
                        </div>
                      ))}
                    </>
                  )
                ) : learnCompleted.length === 0 && historyEntries.length === 0 ? (
                  <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
                    No completed classes yet.
                  </div>
                ) : (
                  <>
                    {learnCompleted.map((session) => (
                      <SessionCard
                        key={session.id}
                        title={`${session.category} · ${session.subcategory}`}
                        subtitle={session.scheduleType}
                        status={session.status}
                        mode={session.mode}
                        meta={
                          session.createdAt
                            ? new Date(session.createdAt).toLocaleDateString()
                            : undefined
                        }
                      />
                    ))}
                    {historyEntries.map((entry) => (
                      <div
                        key={entry}
                        className="rounded-2xl border border-[#243B8F]/15 bg-white p-4"
                      >
                        <p className="font-semibold text-[#101A5C]">{entry}</p>
                      </div>
                    ))}
                  </>
                )}
              </div>
            </section>
          </div>
        ) : (
        <AnimatePresence mode="wait">
          {currentMode === "learn" ? (
            <motion.div
              key="learn"
              initial={{ opacity: 0, x: -20 }}
              animate={{ opacity: 1, x: 0 }}
              exit={{ opacity: 0, x: 20 }}
              transition={{ duration: 0.3 }}
              className="space-y-6"
            >
              <div>
                <h2 className="mb-3 text-lg font-semibold text-[#101A5C]">
                  What do you want to learn?
                </h2>
                <button
                  type="button"
                  onClick={startFreshFindMentor}
                  className="flex w-full items-center gap-3 rounded-2xl border border-[#243B8F]/15 bg-white p-4 transition-colors hover:border-[#243B8F]/40"
                >
                  <Search className="h-5 w-5 text-[#243B8F]" />
                  <span className="flex-1 text-left text-slate-500">
                    Find a mentor...
                  </span>
                  <ChevronRight className="h-5 w-5 text-[#243B8F]/50" />
                </button>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() => navigate("/search")}
                  className="rounded-2xl bg-[#101A5C] p-4 text-left text-white transition hover:bg-[#0c1447]"
                >
                  <MapPin className="mb-2 h-6 w-6 text-[#DFFF2F]" />
                  <p className="font-semibold">Find Nearby</p>
                  <p className="text-xs text-white/70">Discover local mentors</p>
                </button>
                <button
                  type="button"
                  onClick={() => navigate("/profiles/mentee")}
                  className="rounded-2xl bg-[#243B8F] p-4 text-left text-white transition hover:bg-[#1c2f75]"
                >
                  <Users className="mb-2 h-6 w-6 text-[#DFFF2F]" />
                  <p className="font-semibold">Preferences</p>
                  <p className="text-xs text-white/70">Update learning profile</p>
                </button>
              </div>

              <ProgressCard />

              <AiTutorCard />

              <QuizCard />

              <div>
                <div className="mb-3 flex items-center justify-between">
                  <h2 className="text-lg font-semibold text-[#101A5C]">
                    Upcoming Sessions
                  </h2>
                  <button
                    type="button"
                    onClick={goSessionsTab}
                    className="text-sm font-medium text-[#243B8F] hover:text-[#101A5C]"
                  >
                    View all
                  </button>
                </div>
                <div className="space-y-3">
                  {upcomingSessions.length === 0 ? (
                    <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
                      No upcoming requests yet. Create one to get matched.
                    </div>
                  ) : (
                    upcomingSessions.map((session) => (
                      <div
                        key={session.id}
                        className="rounded-2xl border border-[#243B8F]/15 bg-white p-4"
                      >
                        <div className="mb-3 flex items-start justify-between gap-3">
                          <div>
                            <h3 className="font-semibold text-[#101A5C]">
                              {session.category} · {session.subcategory}
                            </h3>
                            <p className="text-sm text-slate-600">
                              {session.scheduleType}
                            </p>
                          </div>
                          <span
                            className={`shrink-0 rounded-full px-3 py-1 text-xs font-medium ${statusClass(session.status)}`}
                          >
                            {session.status.replaceAll("_", " ")}
                          </span>
                        </div>
                        <div className="mb-3 flex items-center gap-4 text-sm text-slate-600">
                          <span className="flex items-center gap-1">
                            <Clock className="h-4 w-4" />
                            {new Date(session.createdAt).toLocaleDateString()}
                          </span>
                          <span className="flex items-center gap-1">
                            {session.mode === "online" ? (
                              <Video className="h-4 w-4" />
                            ) : (
                              <MapPin className="h-4 w-4" />
                            )}
                            {session.mode}
                          </span>
                        </div>
                        <button
                          type="button"
                          onClick={() => void findMentorsForRequest(session)}
                          className="w-full rounded-xl bg-[#243B8F] py-2.5 text-sm font-medium text-white transition hover:bg-[#101A5C]"
                        >
                          Find another mentor
                        </button>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </motion.div>
          ) : (
            <motion.div
              key="teach"
              initial={{ opacity: 0, x: -20 }}
              animate={{ opacity: 1, x: 0 }}
              exit={{ opacity: 0, x: 20 }}
              transition={{ duration: 0.3 }}
              className="space-y-6"
            >
              <div className="grid grid-cols-2 gap-3">
                <div className="rounded-2xl bg-[#101A5C] p-5 text-white">
                  <IndianRupee className="mb-2 h-6 w-6 text-[#DFFF2F]" />
                  <p className="mb-1 text-2xl font-bold">
                    ₹{data.mentor?.hourlyRate ?? data.recommendedPrice}
                  </p>
                  <p className="text-sm text-white/70">MentiMentor rate / hr</p>
                </div>
                <div className="rounded-2xl bg-[#243B8F] p-5 text-white">
                  <Users className="mb-2 h-6 w-6 text-[#DFFF2F]" />
                  <p className="mb-1 text-2xl font-bold">
                    {data.mentor?.mentimentorRating
                      ? Number(data.mentor.mentimentorRating).toFixed(1)
                      : "—"}
                  </p>
                  <p className="text-sm text-white/70">
                    Rating · {data.mentor?.profileCompletenessPercent ?? 0}% profile
                  </p>
                </div>
              </div>

              {data.mentor ? (
                <button
                  type="button"
                  onClick={() => navigate("/rate-students")}
                  className="flex w-full items-center justify-between rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-left"
                >
                  <span>
                    <span className="block font-semibold text-[#101A5C]">Rate your students</span>
                    <span className="text-sm text-slate-600">
                      Give feedback after each class. Students and parents see it.
                    </span>
                  </span>
                  <ChevronRight className="h-5 w-5 text-[#243B8F]" aria-hidden />
                </button>
              ) : null}

              {data.mentor ? <MentorGoogleCalendarPanel /> : null}

              {data.mentor && data.mentor.onboardingStatus !== "COMPLETED" ? (
                <div className="rounded-2xl border border-[#243B8F]/20 bg-[#243B8F]/5 p-4">
                  <p className="mb-1 text-sm font-semibold text-[#101A5C]">
                    Finish your mentor profile before teaching
                  </p>
                  <p className="mb-3 text-sm text-slate-600">
                    Your saved progress is waiting. Complete pending quizzes, interview, or
                    verification to start accepting requests.
                  </p>
                  <button
                    type="button"
                    onClick={() => navigate("/profiles/mentor?edit=continue")}
                    className="w-full rounded-2xl bg-[#DFFF2F] px-4 py-3 text-left text-sm font-semibold text-[#101A5C]"
                  >
                    Continue mentor onboarding →
                  </button>
                </div>
              ) : null}

              {!data.mentor ? (
                <div className="rounded-2xl border border-dashed border-[#243B8F]/30 bg-white p-5">
                  <p className="mb-1 font-semibold text-slate-900">Become a mentor</p>
                  <p className="mb-3 text-sm text-slate-600">
                    Set up your teaching profile to start receiving mentoring requests.
                  </p>
                  <button
                    type="button"
                    onClick={() => navigate("/profiles/mentor")}
                    className="rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white"
                  >
                    Become a mentor →
                  </button>
                </div>
              ) : data.mentor.onboardingStatus === "COMPLETED" ? (
              <div>
                <div className="mb-3 flex items-center justify-between">
                  <h2 className="text-lg font-semibold text-slate-900">
                    New Mentoring Requests
                  </h2>
                  <span className="rounded-full bg-[#243B8F]/10 px-2.5 py-1 text-xs font-medium text-[#243B8F]">
                    {mentorRequests.length} open
                  </span>
                </div>
                {mentorRequestError ? (
                  <p className="mb-3 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-700">
                    {mentorRequestError}
                  </p>
                ) : null}
                <div className="space-y-3">
                  {mentorRequests.length === 0 ? (
                    <div className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-600">
                      No requests yet. Complete capability onboarding so learners can match with you.
                    </div>
                  ) : (
                    mentorRequests.slice(0, 5).map((request) => {
                      const remaining = remainingFor(request);
                      const awaiting = request.status === "AWAITING_CONFIRMATION";
                      return (
                      <div
                        key={request.id}
                        className="rounded-2xl border border-slate-200 bg-white p-4"
                      >
                        <div className="mb-3 flex items-start justify-between">
                          <div>
                            <h3 className="font-semibold text-slate-900">
                              {request.category} · {request.subcategory}
                            </h3>
                            <p className="text-sm text-slate-600">
                              {formatScheduleNotes(
                                request.preferredSchedule,
                                request.scheduleType
                              )}
                              {request.locationPreference
                                ? ` · ${request.locationPreference}`
                                : ""}
                            </p>
                          </div>
                          <span
                            className={`rounded-full px-3 py-1 text-xs font-medium ${statusClass(request.status)}`}
                          >
                            {request.status.replaceAll("_", " ")}
                          </span>
                        </div>
                        {awaiting && remaining != null ? (
                          <div className="mb-3 rounded-xl bg-amber-50 px-3 py-2 text-sm text-amber-900">
                            Confirming your session ·{" "}
                            <span className="font-bold tabular-nums">
                              {formatCountdown(remaining)}
                            </span>{" "}
                            remaining
                          </div>
                        ) : null}
                        <div className="mb-4 flex items-center gap-4 text-sm text-slate-600">
                          <span className="flex items-center gap-1">
                            <Clock className="h-4 w-4" />
                            {request.scheduleType}
                          </span>
                          <span className="flex items-center gap-1">
                            {request.mode === "online" ? (
                              <Video className="h-4 w-4" />
                            ) : (
                              <MapPin className="h-4 w-4" />
                            )}
                            {request.mode}
                          </span>
                        </div>
                        {awaiting ? (
                          <div className="grid grid-cols-2 gap-2">
                            <button
                              type="button"
                              onClick={() =>
                                handleMentorRequestDecision(request.id, "reject")
                              }
                              disabled={actionRequestId === request.id}
                              className="rounded-xl border border-slate-300 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
                            >
                              Release
                            </button>
                            <button
                              type="button"
                              onClick={() =>
                                handleMentorRequestDecision(request.id, "confirm")
                              }
                              disabled={actionRequestId === request.id}
                              className="rounded-xl bg-[#243B8F] py-2 text-sm font-medium text-white transition hover:bg-[#101A5C]"
                            >
                              Confirm session
                            </button>
                          </div>
                        ) : (
                        <div className="grid grid-cols-2 gap-2">
                          <button
                            type="button"
                            onClick={() =>
                              handleMentorRequestDecision(request.id, "reject")
                            }
                            disabled={actionRequestId === request.id}
                            className="rounded-xl border border-slate-300 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
                          >
                            {actionRequestId === request.id
                              ? "Updating..."
                              : "Decline"}
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              handleMentorRequestDecision(request.id, "accept")
                            }
                            disabled={actionRequestId === request.id}
                            className="rounded-xl bg-[#243B8F] py-2 text-sm font-medium text-white transition hover:bg-[#101A5C]"
                          >
                            {actionRequestId === request.id
                              ? "Updating..."
                              : "Accept Request"}
                          </button>
                        </div>
                        )}
                      </div>
                      );
                    })
                  )}
                </div>
              </div>
              ) : null}

              <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
                <h3 className="mb-4 flex items-center gap-2 font-semibold text-[#101A5C]">
                  <TrendingUp className="h-5 w-5 text-[#243B8F]" />
                  Your Performance
                </h3>
                <div className="space-y-3">
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-600">Mentor test</span>
                    <span className="font-semibold text-[#101A5C]">
                      {data.mentor?.testStatus ?? "—"}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-600">
                      Sessions Completed
                    </span>
                    <span className="font-semibold text-[#101A5C]">
                      {data.learningHistory.length}
                    </span>
                  </div>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-600">Price guidance</span>
                    <span className="font-semibold text-[#243B8F]">
                      ₹{data.recommendedPrice}/hr
                    </span>
                  </div>
                </div>
              </div>
            </motion.div>
          )}
        </AnimatePresence>
        )}
      </div>

      <AppBottomNav
        active={activeTab === "sessions" ? "sessions" : null}
        onHome={goHomeTab}
        onSessions={goSessionsTab}
        onProfile={() => navigate("/profiles")}
      />
    </div>
  );
}

function SessionCard({
  title,
  subtitle,
  status,
  mode,
  meta,
}: {
  title: string;
  subtitle?: string | null;
  status: string;
  mode: string;
  meta?: string;
}) {
  return (
    <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4">
      <div className="mb-3 flex items-start justify-between gap-3">
        <div>
          <h3 className="font-semibold text-[#101A5C]">{title}</h3>
          {subtitle ? <p className="text-sm text-slate-600">{subtitle}</p> : null}
        </div>
        <span
          className={`shrink-0 rounded-full px-3 py-1 text-xs font-medium ${statusClass(status)}`}
        >
          {status.replaceAll("_", " ")}
        </span>
      </div>
      <div className="flex flex-wrap items-center gap-4 text-sm text-slate-600">
        {meta ? (
          <span className="flex items-center gap-1">
            <Clock className="h-4 w-4" />
            {meta}
          </span>
        ) : null}
        <span className="flex items-center gap-1">
          {mode === "online" ? (
            <Video className="h-4 w-4" />
          ) : (
            <MapPin className="h-4 w-4" />
          )}
          {mode}
        </span>
      </div>
    </div>
  );
}
