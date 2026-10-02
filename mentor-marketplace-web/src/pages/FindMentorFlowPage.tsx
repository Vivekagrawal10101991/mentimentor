import { useEffect, useMemo, useState, type ReactNode } from "react";
import { Link, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { motion, AnimatePresence } from "motion/react";
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  GraduationCap,
  MapPin,
  Monitor,
  Sparkles,
  Star,
  MapPinned,
  Wifi,
  Home,
  Loader2,
  User,
} from "lucide-react";
import { Logo } from "@/components/Logo";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  GoalPicker,
  LearningPreferenceSelector,
  LevelSelector,
  NonAcademicCategoryGrid,
  SelectableCard,
  SubcategoryPicker,
} from "@/components/nonAcademic/NonAcademicFlowPickers";
import { navigateBack } from "@/lib/navigateBack";
import {
  ACADEMIC_FIELDS,
  EXAM_OPTIONS,
  GRADE_OPTIONS,
  type MatchedMentor,
} from "@/constants/findMentorOptions";
import {
  getNonAcademicCategory,
  getNonAcademicSubcategoryLabel,
  isOtherSubcategory,
} from "@/constants/nonAcademicCatalog";
import {
  FIND_MENTOR_MATCHES_PATH,
  clearFindMentorPrefs,
  clearRematchRequestId,
  getRematchRequestId,
  loadFindMentorPrefs,
  saveFindMentorPrefs,
  type AcademicIntent,
  type FindMentorMode,
  type FindMentorPrefs,
  type FindMentorStep,
  type FindMentorTrack,
} from "@/lib/findMentorPrefs";
import { buildLearningRequestFromPrefs, mapAcademicFieldToCategory } from "@/lib/buildLearningRequest";
import { normalizeApiError } from "@/lib/apiError";
import { navigateRequiringAuth } from "@/lib/postAuthRedirect";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { normalizeMentorSearchResponse } from "@/lib/normalizeMentorSearchResponse";
import { endpoints, httpClient } from "@/services/api";
import type { LearningRequestResponse, MentorSearchItem } from "@/types";

const BLUE = "#243B8F";
const DARK = "#101A5C";

const STEP_ORDER: FindMentorStep[] = [
  "goal",
  "fields",
  "skill",
  "na-goals",
  "na-level",
  "na-preferences",
  "academic-detail",
  "mode",
  "location",
  "matches",
];

function visibleSteps(prefs: FindMentorPrefs): FindMentorStep[] {
  const nonAcademic = prefs.track === "non-academics";
  return STEP_ORDER.filter((s) => {
    if (s === "skill" || s === "na-goals" || s === "na-level" || s === "na-preferences") {
      return nonAcademic;
    }
    if (s === "academic-detail" || s === "mode" || s === "location") {
      if (nonAcademic) return false;
      if (s === "academic-detail") return prefs.track === "academics";
      if (s === "location") return prefs.mode === "offline" || prefs.mode === "both";
      return true;
    }
    return true;
  });
}

function stepIndex(prefs: FindMentorPrefs): number {
  const steps = visibleSteps(prefs);
  const i = steps.indexOf(prefs.step);
  return i >= 0 ? i : 0;
}

function parseStepParam(value: string | null): FindMentorStep | null {
  if (
    value === "goal" ||
    value === "fields" ||
    value === "skill" ||
    value === "na-goals" ||
    value === "na-level" ||
    value === "na-preferences" ||
    value === "academic-detail" ||
    value === "mode" ||
    value === "location" ||
    value === "matches"
  ) {
    return value;
  }
  return null;
}

function OptionCard({
  selected,
  onClick,
  children,
  className = "",
}: {
  selected: boolean;
  onClick: () => void;
  children: ReactNode;
  className?: string;
}) {
  return (
    <SelectableCard selected={selected} onClick={onClick} className={className}>
      {children}
    </SelectableCard>
  );
}

function MentorMatchCard({
  mentor,
  signedIn,
  busy,
  onStart,
  showcaseLink,
  rematch,
  track,
}: {
  mentor: MatchedMentor;
  signedIn: boolean;
  busy: boolean;
  onStart: (mentor: MatchedMentor) => void;
  showcaseLink?: string | null;
  rematch?: boolean;
  track?: FindMentorTrack | null;
}) {
  const specializationLine =
    mentor.specializations && mentor.specializations.length > 0
      ? mentor.specializations.join(" · ")
      : mentor.subjects.length > 0
        ? mentor.subjects.join(" · ")
        : null;
  const levelLine =
    mentor.supportedAcademicLevels && mentor.supportedAcademicLevels.length > 0
      ? mentor.supportedAcademicLevels
          .map(
            (id) => GRADE_OPTIONS.find((g) => g.id === id)?.label ?? id
          )
          .join(" · ")
      : null;
  const roleLabel =
    track === "non-academics"
      ? `${mentor.subjectLabel ?? mentor.subjects[0] ?? "Skill"} Mentor`
      : `${mentor.subjectLabel ?? mentor.subjects[0] ?? "Subject"} Mentor`;

  return (
    <motion.article
      initial={{ opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0 }}
      className="flex flex-col overflow-hidden rounded-3xl bg-white ring-1 ring-black/8 shadow-sm shadow-black/5"
    >
      <div className="flex gap-4 p-5 sm:p-6">
        <img
          src={mentor.photo}
          alt=""
          className="h-20 w-20 shrink-0 rounded-2xl object-cover ring-1 ring-black/6"
        />
        <div className="min-w-0 flex-1">
          <h3 className="truncate text-lg font-bold tracking-tight text-[#101A5C]">
            {mentor.name}
          </h3>
          <p className="mt-0.5 text-sm font-medium text-[#243B8F]">{roleLabel}</p>
          {track === "academics" && levelLine ? (
            <p className="mt-1 text-sm text-[#626262]">{levelLine}</p>
          ) : null}
          {track === "non-academics" && specializationLine ? (
            <p className="mt-1 text-sm text-[#626262]">{specializationLine}</p>
          ) : null}
          <div className="mt-1.5 flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1 rounded-lg bg-[#F6F7F2] px-2 py-0.5 text-sm font-semibold text-[#101A5C]">
              <Star className="h-3.5 w-3.5 fill-amber-400 text-amber-400" />
              {mentor.rating.toFixed(1)}
              <span className="font-medium text-[#626262]">
                ({mentor.reviews})
              </span>
            </span>
            {signedIn ? (
              <span className="text-sm font-semibold tabular-nums text-[#243B8F]">
                ₹{mentor.rate}/hr
              </span>
            ) : null}
          </div>
          {mentor.matchReason ? (
            <p className="mt-2 text-xs font-medium text-[#243B8F]">
              {mentor.matchReason}
            </p>
          ) : null}
          {track !== "non-academics" && specializationLine && !levelLine ? (
            <div className="mt-2 flex flex-wrap gap-1.5">
              {mentor.subjects.map((s) => (
                <span
                  key={s}
                  className="rounded-full bg-[#243B8F]/8 px-2.5 py-0.5 text-xs font-semibold text-[#243B8F]"
                >
                  {s}
                </span>
              ))}
            </div>
          ) : null}
          {showcaseLink ? (
            <Link
              to={showcaseLink}
              className="mt-2 inline-block text-xs font-medium text-[#626262] underline-offset-2 hover:text-[#243B8F] hover:underline"
            >
              See intro & work →
            </Link>
          ) : null}
        </div>
      </div>
      {mentor.qualifications.length > 0 ? (
        <ul className="space-y-1.5 border-t border-black/6 px-5 py-4 sm:px-6">
          {mentor.qualifications.map((q) => (
            <li
              key={q}
              className="flex items-start gap-2 text-sm leading-snug text-[#626262]"
            >
              <Sparkles className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#243B8F]" />
              {q}
            </li>
          ))}
        </ul>
      ) : null}
      <div className="border-t border-black/6 px-5 py-4 sm:px-6">
        <Button
          type="button"
          disabled={busy}
          onClick={() => onStart(mentor)}
          className="w-full rounded-full bg-[#DFFF2F] text-[#101A5C] font-bold hover:bg-[#d4f520] disabled:opacity-50"
        >
          {busy ? "Opening…" : "View mentor"}
          {!busy ? <ArrowRight className="ml-2 h-4 w-4" /> : null}
        </Button>
        {!signedIn ? (
          <p className="mt-2 text-center text-xs text-[#626262]">
            Sign in to send a learning request to this mentor
          </p>
        ) : (
          <p className="mt-2 text-center text-xs text-[#626262]">
            {rematch
              ? "Opens this mentor for your existing request"
              : "Creates your request, then opens this mentor’s page"}
          </p>
        )}
      </div>
    </motion.article>
  );
}

function searchItemToMatched(item: MentorSearchItem): MatchedMentor {
  const pkg =
    item.pricingPackages?.find((p) => p.isActive) ?? item.pricingPackages?.[0];
  const rate = pkg?.priceAmount ? Math.round(pkg.priceAmount / 100) : 400;
  const specializations =
    item.specializations && item.specializations.length > 0
      ? item.specializations
      : (item.expertise ?? [])
          .map((e) => e.subcategoryName || e.subcategoryId)
          .filter(Boolean);
  const categoryId =
    (item.expertise ?? [])
      .map((e) => e.categoryId)
      .find(Boolean) ?? undefined;
  const subjectLabel =
    ACADEMIC_FIELDS.find((f) => f.id === categoryId)?.label ??
    getNonAcademicCategory(categoryId)?.label ??
    categoryId;
  return {
    id: item.mentorId,
    name: item.fullName,
    photo: `https://api.dicebear.com/7.x/initials/svg?seed=${encodeURIComponent(item.fullName)}`,
    rating: Number.isFinite(item.rating) ? item.rating : 4.5,
    reviews: item.totalSessions ?? 0,
    qualifications: item.headline ? [item.headline] : [],
    subjects: specializations.slice(0, 4) as string[],
    mode: ["online", "offline"],
    rate,
    showcase: Boolean(item.hasShowcase),
    matchType: item.matchType,
    matchReason: item.matchReason,
    specializations,
    supportedAcademicLevels: item.supportedAcademicLevels ?? [],
    subjectLabel,
  };
}

function clearNonAcademicFields(): Partial<FindMentorPrefs> {
  return {
    primarySkill: null,
    additionalSkills: [],
    otherSkillText: "",
    goals: [],
    currentLevel: null,
    learningPreferences: [],
  };
}

export function FindMentorFlowPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams, setSearchParams] = useSearchParams();
  const signedIn = !!getStoredAccessToken();
  const rematchRequestId = getRematchRequestId();
  const isRematch = !!rematchRequestId || searchParams.get("rematch") === "1";
  const [submittingMentorId, setSubmittingMentorId] = useState<string | null>(
    null
  );
  const [startError, setStartError] = useState<string | null>(null);
  const [liveMentors, setLiveMentors] = useState<MatchedMentor[]>([]);
  const [matchesLoading, setMatchesLoading] = useState(false);
  const [matchesError, setMatchesError] = useState<string | null>(null);

  const [prefs, setPrefs] = useState<FindMentorPrefs>(() => {
    const stored = loadFindMentorPrefs();
    const fromUrl = parseStepParam(searchParams.get("step"));
    if (fromUrl === "matches") {
      return { ...stored, step: "matches" };
    }
    return stored;
  });

  useEffect(() => {
    saveFindMentorPrefs(prefs);
  }, [prefs]);

  useEffect(() => {
    const fromUrl = parseStepParam(searchParams.get("step"));
    if (fromUrl && fromUrl !== prefs.step) {
      setPrefs((p) => ({ ...p, step: fromUrl }));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  useEffect(() => {
    if (prefs.step !== "matches") {
      return;
    }

    let category: string | undefined;
    let subcategory: string | undefined;
    let academicLevel: string | undefined;

    if (prefs.track === "non-academics") {
      category = prefs.fields[0];
      if (!category || !prefs.primarySkill) return;
      subcategory =
        isOtherSubcategory(prefs.primarySkill) && prefs.otherSkillText.trim()
          ? prefs.otherSkillText.trim()
          : getNonAcademicSubcategoryLabel(category, prefs.primarySkill) ??
            prefs.primarySkill;
    } else {
      const primaryField = prefs.fields[0] ?? null;
      const mapped = mapAcademicFieldToCategory(primaryField);
      if (!mapped) return;
      category = mapped.categoryId;
      subcategory = mapped.subcategoryId;
      academicLevel = prefs.fieldGrades[primaryField ?? ""] || undefined;
    }

    let cancelled = false;
    (async () => {
      setMatchesLoading(true);
      setMatchesError(null);
      try {
        const params: Record<string, string | number> = {
          category,
          matchMode: prefs.mode === "offline" ? "offline" : "online",
          page: 1,
          pageSize: 20,
        };
        if (subcategory) {
          params.subcategory = subcategory;
        }
        if (academicLevel) {
          params.academicLevel = academicLevel;
        }
        if (prefs.mode === "offline" && prefs.areaCode.trim()) {
          params.pinCode = prefs.areaCode.trim();
        }
        const { data } = await httpClient.get(endpoints.mentorsSearch, {
          params,
        });
        if (cancelled) return;
        const normalized = normalizeMentorSearchResponse(data);
        setLiveMentors(normalized.data.map(searchItemToMatched));
      } catch (err) {
        if (!cancelled) {
          setMatchesError(normalizeApiError(err));
          setLiveMentors([]);
        }
      } finally {
        if (!cancelled) setMatchesLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [
    prefs.step,
    prefs.track,
    prefs.fields,
    prefs.fieldGrades,
    prefs.primarySkill,
    prefs.otherSkillText,
    prefs.mode,
    prefs.areaCode,
    isRematch,
  ]);

  function update(patch: Partial<FindMentorPrefs>) {
    setPrefs((p) => ({ ...p, ...patch }));
  }

  function goTo(step: FindMentorStep) {
    update({ step });
    if (step === "matches") {
      setSearchParams(
        isRematch ? { step: "matches", rematch: "1" } : { step: "matches" },
        { replace: true }
      );
    } else if (searchParams.get("step")) {
      setSearchParams({}, { replace: true });
    }
  }

  function goBack() {
    if (isRematch && prefs.step === "matches") {
      clearRematchRequestId();
      navigateBack(navigate, {
        fallback: "/dashboard?mode=learn",
        locationKey: location.key,
      });
      return;
    }
    const steps = visibleSteps(prefs);
    const i = steps.indexOf(prefs.step);
    if (i <= 0) {
      navigateBack(navigate, { fallback: "/", locationKey: location.key });
      return;
    }
    goTo(steps[i - 1]!);
  }

  function goNextFromFields() {
    if (prefs.fields.length === 0) return;
    if (prefs.track === "non-academics") {
      goTo("skill");
      return;
    }
    goTo("academic-detail");
  }

  function goNextFromSkill() {
    if (!prefs.primarySkill) return;
    if (
      isOtherSubcategory(prefs.primarySkill) &&
      !prefs.otherSkillText.trim()
    ) {
      return;
    }
    goTo("na-goals");
  }

  function goNextFromGoals() {
    if (prefs.goals.length < 1) return;
    goTo("na-level");
  }

  function goNextFromLevel() {
    if (!prefs.currentLevel) return;
    goTo("na-preferences");
  }

  function goNextFromPreferences() {
    // Preferences are optional
    update({ mode: prefs.mode ?? "online" });
    goTo("matches");
  }

  function goNextFromAcademicDetail() {
    const allGraded = prefs.fields.every((id) => !!prefs.fieldGrades[id]);
    if (!allGraded || !prefs.intent) return;
    if (prefs.intent === "exam" && !prefs.exam) return;
    goTo("mode");
  }

  function goNextFromMode() {
    if (!prefs.mode) return;
    if (prefs.mode === "offline" || prefs.mode === "both") {
      goTo("location");
    } else {
      goTo("matches");
    }
  }

  function saveLocationAndContinue() {
    if (!prefs.areaCode.trim()) return;
    goTo("matches");
  }

  function mentorProfilePath(mentor: Pick<MatchedMentor, "id" | "showcase">) {
    return mentor.showcase
      ? `/mentors/${mentor.id}/showcase`
      : `/mentors/${mentor.id}/book`;
  }

  async function handleStartLearning(mentor: MatchedMentor) {
    if (!signedIn) {
      navigateRequiringAuth(navigate, FIND_MENTOR_MATCHES_PATH, {
        authPath: "/signup",
      });
      return;
    }
    if (submittingMentorId) return;

    const uuidOk =
      /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
        mentor.id
      );
    if (!uuidOk) {
      setStartError("This mentor listing isn’t bookable yet. Try another match.");
      return;
    }

    // Rematch: open this mentor for the existing request — do not create another request.
    if (isRematch) {
      clearRematchRequestId();
      navigate(mentorProfilePath(mentor));
      return;
    }

    const payload = buildLearningRequestFromPrefs(prefs, {
      mentorName: mentor.name,
      mentorId: mentor.id,
    });
    if (!payload) {
      setStartError("Tell us what you want to learn before starting.");
      goTo("goal");
      return;
    }

    setSubmittingMentorId(mentor.id);
    setStartError(null);
    try {
      await httpClient.post<LearningRequestResponse>(
        endpoints.requestCreate,
        payload
      );
      clearFindMentorPrefs();
      clearRematchRequestId();
      // Open mentor page (packages / book) instead of dumping to the dashboard.
      navigate(mentorProfilePath(mentor), { replace: true });
    } catch (err) {
      setStartError(normalizeApiError(err));
    } finally {
      setSubmittingMentorId(null);
    }
  }

  /** Empty-state CTA: create an open request (no mentor selected) and go to Learn dashboard. */
  async function handleSubmitOpenRequest() {
    if (!signedIn) {
      navigateRequiringAuth(navigate, FIND_MENTOR_MATCHES_PATH, {
        authPath: "/signup",
      });
      return;
    }
    if (submittingMentorId) return;

    const payload = buildLearningRequestFromPrefs(prefs);
    if (!payload) {
      setStartError("Tell us what you want to learn before submitting a request.");
      goTo("goal");
      return;
    }

    setSubmittingMentorId("open-request");
    setStartError(null);
    try {
      await httpClient.post<LearningRequestResponse>(
        endpoints.requestCreate,
        payload
      );
      clearFindMentorPrefs();
      clearRematchRequestId();
      navigate("/dashboard?mode=learn", { replace: true });
    } catch (err) {
      setStartError(normalizeApiError(err));
    } finally {
      setSubmittingMentorId(null);
    }
  }

  const progress = useMemo(() => {
    const steps = visibleSteps(prefs);
    const i = stepIndex(prefs);
    return {
      current: i + 1,
      total: steps.length,
      pct: Math.round((i / Math.max(steps.length - 1, 1)) * 100),
    };
  }, [prefs]);

  const matchedMentors = useMemo(() => liveMentors, [liveMentors]);

  const naCategory = getNonAcademicCategory(prefs.fields[0]);

  const emptyStateSubject = useMemo(() => {
    if (prefs.track === "non-academics") {
      return naCategory?.label ?? "this skill";
    }
    const field = ACADEMIC_FIELDS.find((f) => f.id === prefs.fields[0]);
    return field?.label ?? "this subject";
  }, [prefs.track, prefs.fields, naCategory]);

  const emptyStateMode =
    prefs.mode === "offline"
      ? "Offline"
      : prefs.mode === "both"
        ? "Online"
        : "Online";
  const skillReady =
    !!prefs.primarySkill &&
    (!isOtherSubcategory(prefs.primarySkill) || !!prefs.otherSkillText.trim());

  return (
    <div className="min-h-screen bg-[#F6F7F2] font-[Manrope,sans-serif]">
      <div
        className="pointer-events-none fixed inset-0 opacity-[0.45]"
        style={{
          backgroundImage: `
            radial-gradient(ellipse 80% 50% at 10% -10%, rgba(36,59,143,0.18), transparent),
            radial-gradient(ellipse 60% 40% at 90% 10%, rgba(223,255,47,0.22), transparent),
            radial-gradient(ellipse 50% 30% at 50% 100%, rgba(36,59,143,0.08), transparent)
          `,
        }}
      />

      <header className="sticky top-0 z-30 border-b border-black/6 bg-[#F6F7F2]/90 backdrop-blur-md">
        <div className="mx-auto max-w-2xl px-4 py-3">
          <div className="mb-3 flex items-center gap-3">
            <button
              type="button"
              onClick={goBack}
              className="flex h-9 w-9 items-center justify-center rounded-full hover:bg-black/5 transition-colors"
              aria-label="Go back"
            >
              <ArrowLeft className="h-4 w-4 text-[#101A5C]" />
            </button>
            <Link to="/" className="flex-1">
              <Logo className="h-11 w-auto" />
            </Link>
            {prefs.step !== "matches" ? (
              <span className="text-xs font-medium text-[#626262]">
                Step {progress.current} of {progress.total}
              </span>
            ) : (
              <div className="flex items-center gap-1">
                <Link
                  to="/"
                  className="inline-flex h-9 items-center gap-1.5 rounded-full px-3 text-xs font-semibold text-[#101A5C] transition hover:bg-black/5"
                  aria-label="Go to home"
                >
                  <Home className="h-3.5 w-3.5" />
                  Home
                </Link>
                <Link
                  to={signedIn ? "/profiles" : "/login"}
                  className="inline-flex h-9 items-center gap-1.5 rounded-full px-3 text-xs font-semibold text-[#101A5C] transition hover:bg-black/5"
                  aria-label={signedIn ? "Go to profile" : "Sign in"}
                >
                  <User className="h-3.5 w-3.5" />
                  {signedIn ? "Profile" : "Sign in"}
                </Link>
              </div>
            )}
          </div>
          {prefs.step !== "matches" ? (
            <>
              <div className="mb-1.5 flex gap-1.5">
                {Array.from({ length: progress.total }, (_, i) => (
                  <div
                    key={i}
                    className={`h-1 flex-1 rounded-full transition-all duration-500 ${
                      i < progress.current ? "bg-[#DFFF2F]" : "bg-black/10"
                    }`}
                  />
                ))}
              </div>
              <p className="text-xs text-[#626262]">{progress.pct}% complete</p>
            </>
          ) : null}
        </div>
      </header>

      <main className="relative mx-auto max-w-2xl px-4 py-8 sm:py-12">
        <AnimatePresence mode="wait">
          {prefs.step === "goal" ? (
            <motion.div
              key="goal"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <p className="mb-3 text-sm font-semibold uppercase tracking-wider text-[#243B8F]">
                Find your mentor
              </p>
              <h1 className="text-3xl sm:text-4xl font-extrabold leading-tight text-[#101A5C]">
                What do you want to get better at?{" "}
                <span aria-hidden>👀</span>
              </h1>
              <p className="mt-3 text-base sm:text-lg text-[#626262] leading-relaxed">
                One skill at a time. One step ahead.
              </p>

              <div className="mt-10 grid gap-4 sm:grid-cols-2">
                <OptionCard
                  selected={prefs.track === "academics"}
                  onClick={() => {
                    update({
                      track: "academics" as FindMentorTrack,
                      fields: [],
                      fieldGrades: {},
                      intent: null,
                      exam: null,
                      ...clearNonAcademicFields(),
                    });
                  }}
                  className="rounded-3xl bg-white p-6 sm:p-7"
                >
                  <div
                    className="mb-5 flex h-14 w-14 items-center justify-center rounded-2xl"
                    style={{ backgroundColor: BLUE }}
                  >
                    <GraduationCap className="h-7 w-7 text-[#DFFF2F]" />
                  </div>
                  <h2 className="text-xl font-bold text-[#101A5C]">Academics</h2>
                  <p className="mt-2 text-sm leading-relaxed text-[#626262]">
                    School subjects, competitive exams, and deeper understanding of
                    concepts — matched to your grade and goals.
                  </p>
                </OptionCard>

                <OptionCard
                  selected={prefs.track === "non-academics"}
                  onClick={() => {
                    update({
                      track: "non-academics" as FindMentorTrack,
                      fields: [],
                      fieldGrades: {},
                      intent: null,
                      exam: null,
                      ...clearNonAcademicFields(),
                    });
                  }}
                  className="rounded-3xl bg-white p-6 sm:p-7"
                >
                  <div
                    className="mb-5 flex h-14 w-14 items-center justify-center rounded-2xl"
                    style={{ backgroundColor: DARK }}
                  >
                    <BookOpen className="h-7 w-7 text-[#DFFF2F]" />
                  </div>
                  <h2 className="text-xl font-bold text-[#101A5C]">Skills & hobbies</h2>
                  <p className="mt-2 text-sm leading-relaxed text-[#626262]">
                    Cooking, dance, music, fitness, investing knowledge, and more —
                    learn with someone who does it well.
                  </p>
                </OptionCard>
              </div>

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={!prefs.track}
                  onClick={() => goTo("fields")}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "fields" && prefs.track === "non-academics" ? (
            <motion.div
              key="fields-na"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                What do you want to get better at?{" "}
                <span aria-hidden>👀</span>
              </h1>
              <p className="mt-2 text-[#626262]">
                Pick something you&apos;re curious about. We&apos;ll help you find
                someone who knows it.
              </p>

              <div className="mt-8">
                <NonAcademicCategoryGrid
                  selectedId={prefs.fields[0] ?? null}
                  onSelect={(id) =>
                    update({
                      fields: [id],
                      ...clearNonAcademicFields(),
                    })
                  }
                />
              </div>

              {naCategory?.disclaimer ? (
                <p className="mt-4 rounded-2xl bg-white/80 px-4 py-3 text-xs leading-relaxed text-[#626262] ring-1 ring-black/6">
                  {naCategory.disclaimer}
                </p>
              ) : null}

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={prefs.fields.length === 0}
                  onClick={goNextFromFields}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "fields" && prefs.track === "academics" ? (
            <motion.div
              key="fields-ac"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                Which subjects do you want to learn?
              </h1>
              <p className="mt-2 text-[#626262]">
                Pick one or more — you can refine later.
              </p>

              <div className="mt-8 grid grid-cols-2 gap-3 sm:gap-4">
                {ACADEMIC_FIELDS.map((field) => {
                  const Icon = field.icon;
                  const selected = prefs.fields.includes(field.id);
                  return (
                    <OptionCard
                      key={field.id}
                      selected={selected}
                      onClick={() => {
                        if (selected) {
                          const nextGrades = { ...prefs.fieldGrades };
                          delete nextGrades[field.id];
                          update({
                            fields: prefs.fields.filter((f) => f !== field.id),
                            fieldGrades: nextGrades,
                          });
                        } else {
                          update({
                            fields: [...prefs.fields, field.id],
                          });
                        }
                      }}
                      className="rounded-2xl bg-white p-4 sm:p-5"
                    >
                      <div
                        className={`mb-3 flex h-10 w-10 items-center justify-center rounded-xl ${
                          selected ? "bg-[#DFFF2F]" : "bg-[#243B8F]/10"
                        }`}
                      >
                        <Icon
                          className={`h-5 w-5 ${
                            selected ? "text-[#101A5C]" : "text-[#243B8F]"
                          }`}
                        />
                      </div>
                      <p className="font-bold text-[#101A5C]">{field.label}</p>
                      {field.hint ? (
                        <p className="mt-0.5 text-xs text-[#626262]">{field.hint}</p>
                      ) : null}
                    </OptionCard>
                  );
                })}
              </div>

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={prefs.fields.length === 0}
                  onClick={goNextFromFields}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "skill" && prefs.fields[0] ? (
            <motion.div
              key="skill"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <p className="mb-2 text-sm font-semibold text-[#243B8F]">
                {naCategory?.label ?? "Skill"}
              </p>
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                What would you like to learn?
              </h1>
              <p className="mt-2 text-[#626262]">
                Choose your main focus. You can add a couple more if you want.
              </p>

              <div className="mt-8">
                <SubcategoryPicker
                  categoryId={prefs.fields[0]}
                  primarySkill={prefs.primarySkill}
                  additionalSkills={prefs.additionalSkills}
                  otherSkillText={prefs.otherSkillText}
                  onPrimaryChange={(id) =>
                    update({
                      primarySkill: id,
                      additionalSkills: prefs.additionalSkills.filter(
                        (s) => s !== id
                      ),
                      otherSkillText:
                        id === "other" || prefs.additionalSkills.includes("other")
                          ? prefs.otherSkillText
                          : "",
                    })
                  }
                  onToggleAdditional={(id) => {
                    const on = prefs.additionalSkills.includes(id);
                    update({
                      additionalSkills: on
                        ? prefs.additionalSkills.filter((s) => s !== id)
                        : [...prefs.additionalSkills, id],
                    });
                  }}
                  onOtherTextChange={(text) => update({ otherSkillText: text })}
                />
              </div>

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={!skillReady}
                  onClick={goNextFromSkill}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "na-goals" && prefs.fields[0] ? (
            <motion.div
              key="na-goals"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                What are you hoping to do?
              </h1>
              <div className="mt-8">
                <GoalPicker
                  categoryId={prefs.fields[0]}
                  selected={prefs.goals}
                  onChange={(goals) => update({ goals })}
                />
              </div>
              <div className="mt-8">
                <Button
                  type="button"
                  disabled={prefs.goals.length < 1}
                  onClick={goNextFromGoals}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "na-level" ? (
            <motion.div
              key="na-level"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                Where are you starting from?
              </h1>
              <p className="mt-2 text-[#626262]">
                No quiz — just so we can match you with the right mentor.
              </p>
              <div className="mt-8">
                <LevelSelector
                  selected={prefs.currentLevel}
                  onSelect={(id) => update({ currentLevel: id })}
                />
              </div>
              <div className="mt-8">
                <Button
                  type="button"
                  disabled={!prefs.currentLevel}
                  onClick={goNextFromLevel}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "na-preferences" ? (
            <motion.div
              key="na-preferences"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                I&apos;d like to learn…
              </h1>
              <p className="mt-2 text-[#626262]">
                Optional — skip if you&apos;re not sure yet.
              </p>
              <div className="mt-8">
                <LearningPreferenceSelector
                  selected={prefs.learningPreferences}
                  onChange={(learningPreferences) =>
                    update({ learningPreferences })
                  }
                />
              </div>
              <div className="mt-8 flex flex-wrap gap-3">
                <Button
                  type="button"
                  onClick={goNextFromPreferences}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F]"
                >
                  See mentors <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => {
                    update({ learningPreferences: [] });
                    goNextFromPreferences();
                  }}
                  className="w-full sm:w-auto rounded-full border-black/10 bg-white px-6 font-semibold text-[#101A5C]"
                >
                  Skip for now
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "academic-detail" ? (
            <motion.div
              key="academic-detail"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                Tell us your level & goal
              </h1>
              <p className="mt-2 text-[#626262]">
                Set a grade for each subject so we match mentors at the right pace.
              </p>

              <div className="mt-8 space-y-6">
                {prefs.fields.map((fieldId) => {
                  const field = ACADEMIC_FIELDS.find((f) => f.id === fieldId);
                  if (!field) return null;
                  const Icon = field.icon;
                  return (
                    <div
                      key={fieldId}
                      className="rounded-3xl bg-white p-5 ring-1 ring-black/6 sm:p-6"
                    >
                      <div className="mb-4 flex items-center gap-3">
                        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#243B8F]/10">
                          <Icon className="h-5 w-5 text-[#243B8F]" />
                        </div>
                        <div>
                          <h2 className="font-bold text-[#101A5C]">{field.label}</h2>
                          <p className="text-xs text-[#626262]">
                            Grade / level for this subject
                          </p>
                        </div>
                      </div>
                      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
                        {GRADE_OPTIONS.map((g) => (
                          <OptionCard
                            key={g.id}
                            selected={prefs.fieldGrades[fieldId] === g.id}
                            onClick={() =>
                              update({
                                fieldGrades: {
                                  ...prefs.fieldGrades,
                                  [fieldId]: g.id,
                                },
                              })
                            }
                            className="rounded-2xl bg-[#F6F7F2] px-3 py-3 text-center"
                          >
                            <span className="text-sm font-semibold text-[#101A5C]">
                              {g.label}
                            </span>
                          </OptionCard>
                        ))}
                      </div>
                    </div>
                  );
                })}
              </div>

              <h2 className="mt-8 mb-3 text-sm font-bold uppercase tracking-wider text-[#243B8F]">
                How do you want to learn?
              </h2>
              <div className="grid gap-3 sm:grid-cols-2">
                <OptionCard
                  selected={prefs.intent === "exam"}
                  onClick={() =>
                    update({ intent: "exam" as AcademicIntent, exam: prefs.exam })
                  }
                  className="rounded-2xl bg-white p-5"
                >
                  <p className="font-bold text-[#101A5C]">For a specific exam</p>
                  <p className="mt-1 text-sm text-[#626262]">
                    JEE, NEET, boards, olympiads, and more.
                  </p>
                </OptionCard>
                <OptionCard
                  selected={prefs.intent === "casual"}
                  onClick={() =>
                    update({ intent: "casual" as AcademicIntent, exam: null })
                  }
                  className="rounded-2xl bg-white p-5"
                >
                  <p className="font-bold text-[#101A5C]">Understand a subject</p>
                  <p className="mt-1 text-sm text-[#626262]">
                    Casual depth — concepts at your own pace.
                  </p>
                </OptionCard>
              </div>

              {prefs.intent === "exam" ? (
                <motion.div
                  initial={{ opacity: 0, height: 0 }}
                  animate={{ opacity: 1, height: "auto" }}
                  className="mt-6"
                >
                  <h2 className="mb-3 text-sm font-bold uppercase tracking-wider text-[#243B8F]">
                    Which exam?
                  </h2>
                  <div className="grid grid-cols-2 gap-2.5">
                    {EXAM_OPTIONS.map((e) => (
                      <OptionCard
                        key={e.id}
                        selected={prefs.exam === e.id}
                        onClick={() => update({ exam: e.id })}
                        className="rounded-2xl bg-white px-3 py-3 text-center"
                      >
                        <span className="text-sm font-semibold text-[#101A5C]">
                          {e.label}
                        </span>
                      </OptionCard>
                    ))}
                  </div>
                </motion.div>
              ) : null}

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={
                    !prefs.fields.every((id) => !!prefs.fieldGrades[id]) ||
                    !prefs.intent ||
                    (prefs.intent === "exam" && !prefs.exam)
                  }
                  onClick={goNextFromAcademicDetail}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "mode" ? (
            <motion.div
              key="mode"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                Online, offline, or both?
              </h1>
              <p className="mt-2 text-[#626262]">
                Choose how you prefer to learn with your mentor.
              </p>

              <div className="mt-8 grid gap-3">
                {(
                  [
                    {
                      id: "online" as FindMentorMode,
                      title: "Online",
                      desc: "Video sessions from anywhere — flexible and easy to start.",
                      icon: Wifi,
                    },
                    {
                      id: "offline" as FindMentorMode,
                      title: "Offline",
                      desc: "In-person sessions near you.",
                      icon: MapPinned,
                    },
                    {
                      id: "both" as FindMentorMode,
                      title: "Both",
                      desc: "Stay open — online when needed, offline when it works.",
                      icon: Monitor,
                    },
                  ] as const
                ).map((opt) => {
                  const Icon = opt.icon;
                  return (
                    <OptionCard
                      key={opt.id}
                      selected={prefs.mode === opt.id}
                      onClick={() => update({ mode: opt.id })}
                      className="flex items-start gap-4 rounded-2xl bg-white p-5"
                    >
                      <div
                        className={`flex h-12 w-12 shrink-0 items-center justify-center rounded-xl ${
                          prefs.mode === opt.id
                            ? "bg-[#DFFF2F]"
                            : "bg-[#243B8F]/10"
                        }`}
                      >
                        <Icon
                          className={`h-5 w-5 ${
                            prefs.mode === opt.id
                              ? "text-[#101A5C]"
                              : "text-[#243B8F]"
                          }`}
                        />
                      </div>
                      <div>
                        <p className="font-bold text-[#101A5C]">{opt.title}</p>
                        <p className="mt-1 text-sm text-[#626262]">{opt.desc}</p>
                      </div>
                    </OptionCard>
                  );
                })}
              </div>

              <p className="mt-5 text-sm leading-relaxed text-[#626262]">
                <span className="font-semibold text-[#101A5C]">*</span> Offline
                scheduling is subject to availability of mentors in your area.
              </p>

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={!prefs.mode}
                  onClick={goNextFromMode}
                  className="w-full sm:w-auto rounded-full bg-[#101A5C] px-8 font-bold text-white hover:bg-[#243B8F] disabled:opacity-40"
                >
                  Continue <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "location" ? (
            <motion.div
              key="location"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <div className="mb-6 flex h-14 w-14 items-center justify-center rounded-2xl bg-[#243B8F]">
                <MapPin className="h-7 w-7 text-[#DFFF2F]" />
              </div>
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                Where should we look?
              </h1>
              <p className="mt-2 text-[#626262]">
                Share your area so we can check offline mentor availability nearby.
              </p>

              <div className="mt-8 space-y-4 rounded-3xl bg-white p-5 sm:p-6 ring-1 ring-black/6">
                <div>
                  <label
                    htmlFor="area-code"
                    className="mb-1.5 block text-sm font-semibold text-[#101A5C]"
                  >
                    Area / PIN code <span className="text-red-500">*</span>
                  </label>
                  <Input
                    id="area-code"
                    value={prefs.areaCode}
                    onChange={(e) => update({ areaCode: e.target.value })}
                    placeholder="e.g. 560001"
                    className="rounded-2xl border-black/10 bg-[#F6F7F2]"
                    inputMode="numeric"
                    autoComplete="postal-code"
                  />
                </div>
                <div>
                  <label
                    htmlFor="address"
                    className="mb-1.5 block text-sm font-semibold text-[#101A5C]"
                  >
                    Address{" "}
                    <span className="font-normal text-[#626262]">(optional)</span>
                  </label>
                  <Input
                    id="address"
                    value={prefs.address}
                    onChange={(e) => update({ address: e.target.value })}
                    placeholder="Neighbourhood, landmark, or locality"
                    className="rounded-2xl border-black/10 bg-[#F6F7F2]"
                    autoComplete="street-address"
                  />
                </div>
              </div>

              <div className="mt-8">
                <Button
                  type="button"
                  disabled={!prefs.areaCode.trim()}
                  onClick={saveLocationAndContinue}
                  className="w-full sm:w-auto rounded-full bg-[#DFFF2F] px-8 font-bold text-[#101A5C] hover:bg-[#d4f520] disabled:opacity-40"
                >
                  Save &amp; see mentors <ArrowRight className="ml-2 h-4 w-4" />
                </Button>
              </div>
            </motion.div>
          ) : null}

          {prefs.step === "matches" ? (
            <motion.div
              key="matches"
              initial={{ opacity: 0, y: 20 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -12 }}
              transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
            >
              <h1 className="text-2xl sm:text-3xl font-extrabold text-[#101A5C]">
                {isRematch
                  ? "Mentors for your request"
                  : prefs.track === "non-academics"
                    ? "People who can help"
                    : "Mentors who fit your needs"}
              </h1>
              <p className="mt-2 text-[#626262]">
                {prefs.track === "non-academics" ? (
                  <>
                    Based on{" "}
                    {naCategory?.label ?? "your skill"}
                    {prefs.primarySkill
                      ? ` · ${
                          getNonAcademicSubcategoryLabel(
                            prefs.fields[0],
                            prefs.primarySkill
                          ) ?? prefs.otherSkillText
                        }`
                      : ""}
                    {prefs.goals.length
                      ? ` · ${prefs.goals.length} goal${prefs.goals.length > 1 ? "s" : ""}`
                      : ""}
                    .
                  </>
                ) : (
                  <>
                    Based on what you shared
                    {prefs.fields.length > 0
                      ? ` — ${prefs.fields.length} focus area${
                          prefs.fields.length > 1 ? "s" : ""
                        }`
                      : ""}
                    {prefs.mode ? ` · ${prefs.mode}` : ""}
                    {prefs.areaCode ? ` · ${prefs.areaCode}` : ""}.
                  </>
                )}{" "}
                {isRematch
                  ? "Pick someone for this existing request — we won’t create a new one."
                  : signedIn
                    ? "Pick someone — we’ll create your request and open their mentor page."
                    : "View mentor to sign in, then request a mentor."}
              </p>

              {startError || matchesError ? (
                <p
                  className="mt-4 rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
                  role="alert"
                >
                  {startError || matchesError}
                </p>
              ) : null}

              {matchesLoading ? (
                <div className="mt-10 flex items-center justify-center gap-2 text-sm text-[#626262]">
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Finding mentors…
                </div>
              ) : matchedMentors.length === 0 ? (
                <div className="mt-8 rounded-3xl bg-white p-8 text-center ring-1 ring-black/6">
                  <p className="font-semibold text-[#101A5C]">
                    No {emptyStateSubject} mentors are currently available for{" "}
                    {emptyStateMode} sessions.
                  </p>
                  <p className="mt-2 text-sm text-[#626262]">
                    {isRematch
                      ? "Your existing request stays active. Try switching online/offline, or wait for mentors with matching expertise."
                      : "Try switching mode, explore a related subject, or submit a request so we can notify you when mentors are available."}
                  </p>
                  {isRematch ? (
                    <Button
                      type="button"
                      onClick={() => {
                        clearRematchRequestId();
                        navigate("/dashboard?mode=learn", { replace: true });
                      }}
                      className="mt-6 rounded-full bg-[#101A5C] px-8 font-bold text-white"
                    >
                      Back to Learn dashboard
                    </Button>
                  ) : signedIn ? (
                    <Button
                      type="button"
                      disabled={!!submittingMentorId}
                      onClick={() => void handleSubmitOpenRequest()}
                      className="mt-6 rounded-full bg-[#101A5C] px-8 font-bold text-white"
                    >
                      {submittingMentorId === "open-request"
                        ? "Creating request…"
                        : "Submit learning request"}
                    </Button>
                  ) : (
                    <Button
                      type="button"
                      onClick={() =>
                        navigateRequiringAuth(navigate, FIND_MENTOR_MATCHES_PATH, {
                          authPath: "/signup",
                        })
                      }
                      className="mt-6 rounded-full bg-[#101A5C] px-8 font-bold text-white"
                    >
                      Sign in to submit request
                    </Button>
                  )}
                </div>
              ) : (
                <div className="mt-8 grid gap-5">
                  {matchedMentors.map((mentor, i) => (
                    <motion.div
                      key={mentor.id}
                      initial={{ opacity: 0, y: 16 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ delay: i * 0.06 }}
                    >
                      <MentorMatchCard
                        mentor={mentor}
                        signedIn={signedIn}
                        busy={submittingMentorId === mentor.id}
                        onStart={handleStartLearning}
                        rematch={isRematch}
                        track={prefs.track}
                        showcaseLink={
                          mentor.showcase
                            ? `/mentors/${mentor.id}/showcase`
                            : null
                        }
                      />
                    </motion.div>
                  ))}
                </div>
              )}
            </motion.div>
          ) : null}
        </AnimatePresence>
      </main>
    </div>
  );
}
