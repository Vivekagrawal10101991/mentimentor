/** Guest find-mentor quiz answers — persisted so auth can return to matches. */

export type FindMentorTrack = "academics" | "non-academics";
export type FindMentorMode = "online" | "offline" | "both";
export type AcademicIntent = "exam" | "casual";

export type FindMentorStep =
  | "goal"
  | "fields"
  | "skill"
  | "na-goals"
  | "na-level"
  | "na-preferences"
  | "academic-detail"
  | "mode"
  | "location"
  | "matches";

export type FindMentorPrefs = {
  track: FindMentorTrack | null;
  /** Academic: multi-select subjects. Non-academic: single primary category id. */
  fields: string[];
  /** Grade/level per academic field id */
  fieldGrades: Record<string, string>;
  intent: AcademicIntent | null;
  exam: string | null;
  mode: FindMentorMode | null;
  areaCode: string;
  address: string;
  step: FindMentorStep;
  /** Non-academic primary subcategory id */
  primarySkill: string | null;
  /** Optional additional subcategory ids (same category) */
  additionalSkills: string[];
  /** Free text when primary or additional skill is Other */
  otherSkillText: string;
  /** 1–3 goal ids from subject-aware catalog */
  goals: string[];
  /** Self-assessment level id */
  currentLevel: string | null;
  /** Optional learning preference ids */
  learningPreferences: string[];
};

const STORAGE_KEY = "mm_find_mentor_prefs";

export const EMPTY_FIND_MENTOR_PREFS: FindMentorPrefs = {
  track: null,
  fields: [],
  fieldGrades: {},
  intent: null,
  exam: null,
  mode: null,
  areaCode: "",
  address: "",
  step: "goal",
  primarySkill: null,
  additionalSkills: [],
  otherSkillText: "",
  goals: [],
  currentLevel: null,
  learningPreferences: [],
};

const VALID_STEPS = new Set<FindMentorStep>([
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
]);

export function loadFindMentorPrefs(): FindMentorPrefs {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    if (!raw) return { ...EMPTY_FIND_MENTOR_PREFS };
    const parsed = JSON.parse(raw) as Partial<FindMentorPrefs> & {
      grade?: string | null;
    };
    const fieldGrades =
      parsed.fieldGrades && typeof parsed.fieldGrades === "object"
        ? parsed.fieldGrades
        : {};
    if (
      Object.keys(fieldGrades).length === 0 &&
      parsed.grade &&
      Array.isArray(parsed.fields)
    ) {
      for (const id of parsed.fields) {
        fieldGrades[id] = parsed.grade;
      }
    }
    const step =
      parsed.step && VALID_STEPS.has(parsed.step as FindMentorStep)
        ? (parsed.step as FindMentorStep)
        : "goal";
    return {
      ...EMPTY_FIND_MENTOR_PREFS,
      ...parsed,
      fields: Array.isArray(parsed.fields) ? parsed.fields : [],
      fieldGrades,
      primarySkill: parsed.primarySkill ?? null,
      additionalSkills: Array.isArray(parsed.additionalSkills)
        ? parsed.additionalSkills
        : [],
      otherSkillText:
        typeof parsed.otherSkillText === "string" ? parsed.otherSkillText : "",
      goals: Array.isArray(parsed.goals) ? parsed.goals.slice(0, 3) : [],
      currentLevel: parsed.currentLevel ?? null,
      learningPreferences: Array.isArray(parsed.learningPreferences)
        ? parsed.learningPreferences
        : [],
      step,
    };
  } catch {
    return { ...EMPTY_FIND_MENTOR_PREFS };
  }
}

export function saveFindMentorPrefs(prefs: FindMentorPrefs): void {
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(prefs));
  } catch {
    /* ignore */
  }
}

export function clearFindMentorPrefs(): void {
  try {
    sessionStorage.removeItem(STORAGE_KEY);
  } catch {
    /* ignore */
  }
}

const REMATCH_KEY = "mm_find_mentor_rematch_request_id";

/** Existing learning request we're browsing mentors for (do not create a new request). */
export function setRematchRequestId(requestId: string | null): void {
  try {
    if (!requestId) {
      sessionStorage.removeItem(REMATCH_KEY);
      return;
    }
    sessionStorage.setItem(REMATCH_KEY, requestId);
  } catch {
    /* ignore */
  }
}

export function getRematchRequestId(): string | null {
  try {
    return sessionStorage.getItem(REMATCH_KEY);
  } catch {
    return null;
  }
}

export function clearRematchRequestId(): void {
  setRematchRequestId(null);
}

/** After auth, always land on the mentor matches step of this flow. */
export const FIND_MENTOR_MATCHES_PATH = "/find-mentor?step=matches";
