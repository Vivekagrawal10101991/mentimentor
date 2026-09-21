import {
  getNonAcademicCategory,
  LEGACY_NON_ACADEMIC_CATEGORY_IDS,
  NON_ACADEMIC_CATEGORY_IDS,
} from "@/constants/nonAcademicCatalog";
import {
  EMPTY_FIND_MENTOR_PREFS,
  type FindMentorMode,
  type FindMentorPrefs,
} from "@/lib/findMentorPrefs";

type RequestLike = {
  category: string;
  subcategory: string;
  mode: string;
  requestTrack?: string | null;
  goals?: string[] | null;
  currentLevel?: string | null;
  learningPreferences?: string[] | null;
  additionalSkills?: string[] | null;
  otherDescription?: string | null;
  locationPreference?: string | null;
};

function isNonAcademicRequest(req: RequestLike): boolean {
  const track = (req.requestTrack ?? "").toLowerCase();
  if (track === "non-academic" || track === "non_academic") return true;
  if (track === "academic") return false;
  return (
    NON_ACADEMIC_CATEGORY_IDS.includes(req.category) ||
    (LEGACY_NON_ACADEMIC_CATEGORY_IDS as readonly string[]).includes(req.category)
  );
}

/**
 * Rebuild find-mentor prefs so we can open the matches list for an existing request
 * without running the quiz again or creating a new request.
 */
export function prefsFromExistingRequest(req: RequestLike): FindMentorPrefs {
  const mode: FindMentorMode =
    req.mode === "offline" ? "offline" : req.mode === "both" ? "both" : "online";

  const location = (req.locationPreference ?? "").trim();
  const [areaCode, ...addressParts] = location
    ? location.split(/[—\-]/).map((s) => s.trim())
    : ["", ""];

  if (isNonAcademicRequest(req)) {
    const cat = getNonAcademicCategory(req.category);
    const sub = cat?.subcategories.find(
      (s) =>
        s.id === req.subcategory ||
        s.label.toLowerCase() === req.subcategory.toLowerCase()
    );
    return {
      ...EMPTY_FIND_MENTOR_PREFS,
      track: "non-academics",
      fields: [req.category],
      primarySkill: sub?.id ?? "other",
      otherSkillText: sub
        ? req.otherDescription?.trim() ?? ""
        : req.otherDescription?.trim() || req.subcategory,
      additionalSkills: req.additionalSkills ?? [],
      goals: req.goals ?? [],
      currentLevel: req.currentLevel ?? null,
      learningPreferences: req.learningPreferences ?? [],
      mode,
      areaCode: areaCode || "",
      address: addressParts.join(" — "),
      step: "matches",
    };
  }

  // Academic marketplace buckets (technology / career) from create payload.
  const academicField =
    req.category === "technology"
      ? "coding"
      : req.category === "career"
        ? "interview-prep"
        : "math";

  return {
    ...EMPTY_FIND_MENTOR_PREFS,
    track: "academics",
    fields: [academicField],
    fieldGrades: { [academicField]: "college" },
    intent: "casual",
    mode,
    areaCode: areaCode || "",
    address: addressParts.join(" — "),
    step: "matches",
  };
}
