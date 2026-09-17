/** Guest find-mentor quiz answers — persisted so auth can return to matches. */

export type FindMentorTrack = "academics" | "non-academics";
export type FindMentorMode = "online" | "offline" | "both";
export type AcademicIntent = "exam" | "casual";

export type FindMentorStep =
  | "goal"
  | "fields"
  | "academic-detail"
  | "mode"
  | "location"
  | "matches";

export type FindMentorPrefs = {
  track: FindMentorTrack | null;
  fields: string[];
  /** Grade/level per academic field id */
  fieldGrades: Record<string, string>;
  intent: AcademicIntent | null;
  exam: string | null;
  mode: FindMentorMode | null;
  areaCode: string;
  address: string;
  step: FindMentorStep;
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
};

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
    // Migrate legacy single `grade` onto each selected field
    if (
      Object.keys(fieldGrades).length === 0 &&
      parsed.grade &&
      Array.isArray(parsed.fields)
    ) {
      for (const id of parsed.fields) {
        fieldGrades[id] = parsed.grade;
      }
    }
    return {
      ...EMPTY_FIND_MENTOR_PREFS,
      ...parsed,
      fields: Array.isArray(parsed.fields) ? parsed.fields : [],
      fieldGrades,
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

/** After auth, always land on the mentor matches step of this flow. */
export const FIND_MENTOR_MATCHES_PATH = "/find-mentor?step=matches";
