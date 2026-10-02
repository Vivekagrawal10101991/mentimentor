import type { CreateLearningRequestPayload } from "@/types";
import type { FindMentorPrefs } from "@/lib/findMentorPrefs";
import {
  ACADEMIC_FIELDS,
  EXAM_OPTIONS,
  GRADE_OPTIONS,
  NON_ACADEMIC_FIELDS,
} from "@/constants/findMentorOptions";
import {
  getNonAcademicCategory,
  getNonAcademicSubcategoryLabel,
  NON_ACADEMIC_LEARNING_PREFERENCES,
  NON_ACADEMIC_LEVELS,
  isOtherSubcategory,
} from "@/constants/nonAcademicCatalog";

/**
 * Map academic find-mentor fields onto marketplace category IDs.
 * Category IDs match mentor onboarding / MentorTrack.ACADEMIC_CATEGORIES.
 */
export function mapAcademicFieldToCategory(field: string | null): {
  categoryId: string;
  subcategoryId: string;
} | null {
  if (!field) return null;
  const academic = ACADEMIC_FIELDS.find((f) => f.id === field);
  if (academic) {
    // Subcategory is a ranking hint only — hard filter is category + mode.
    return { categoryId: field, subcategoryId: "general" };
  }
  return null;
}

function fieldLabel(fieldId: string): string {
  const all = [...ACADEMIC_FIELDS, ...NON_ACADEMIC_FIELDS];
  return all.find((f) => f.id === fieldId)?.label ?? fieldId;
}

function gradeLabel(gradeId: string | undefined): string | null {
  if (!gradeId) return null;
  return GRADE_OPTIONS.find((g) => g.id === gradeId)?.label ?? gradeId;
}

function examLabel(examId: string | null): string | null {
  if (!examId) return null;
  return EXAM_OPTIONS.find((e) => e.id === examId)?.label ?? examId;
}

function resolveNonAcademicSubcategoryLabel(prefs: FindMentorPrefs): string {
  const categoryId = prefs.fields[0] ?? null;
  if (isOtherSubcategory(prefs.primarySkill) && prefs.otherSkillText.trim()) {
    return prefs.otherSkillText.trim().slice(0, 120);
  }
  return (
    getNonAcademicSubcategoryLabel(categoryId, prefs.primarySkill) ??
    prefs.primarySkill ??
    "General"
  );
}

function buildNonAcademicScheduleNotes(
  prefs: FindMentorPrefs,
  options?: { mentorName?: string; mentorId?: string }
): string {
  const category = getNonAcademicCategory(prefs.fields[0]);
  const goalLabels =
    prefs.goals
      .map((id) => category?.goals.find((g) => g.id === id)?.label ?? id)
      .filter(Boolean) ?? [];
  const level =
    NON_ACADEMIC_LEVELS.find((l) => l.id === prefs.currentLevel)?.label ?? null;
  const prefLabels = prefs.learningPreferences
    .map(
      (id) =>
        NON_ACADEMIC_LEARNING_PREFERENCES.find((p) => p.id === id)?.label ?? id
    )
    .filter(Boolean);
  const extraSkills = prefs.additionalSkills
    .map((id) => {
      if (isOtherSubcategory(id) && prefs.otherSkillText.trim()) {
        return prefs.otherSkillText.trim();
      }
      return getNonAcademicSubcategoryLabel(prefs.fields[0], id) ?? id;
    })
    .filter(Boolean);

  return [
    options?.mentorName ? `Preferred mentor: ${options.mentorName}` : null,
    options?.mentorId ? `Mentor ref: ${options.mentorId}` : null,
    goalLabels.length ? `Goals: ${goalLabels.join(", ")}` : null,
    level ? `Starting from: ${level}` : null,
    prefLabels.length ? `Learning style: ${prefLabels.join(", ")}` : null,
    extraSkills.length ? `Also interested in: ${extraSkills.join(", ")}` : null,
  ]
    .filter(Boolean)
    .join(" · ")
    .slice(0, 512);
}

/**
 * Build a learning-request payload from guest quiz prefs + optional mentor label.
 * Academic and non-academic paths stay separate in payload shape and category IDs.
 */
export function buildLearningRequestFromPrefs(
  prefs: FindMentorPrefs,
  options?: { mentorName?: string; mentorId?: string }
): CreateLearningRequestPayload | null {
  const mode: "online" | "offline" =
    prefs.mode === "offline" ? "offline" : "online";

  if (prefs.track === "non-academics") {
    const categoryId = prefs.fields[0];
    if (!categoryId || !prefs.primarySkill) return null;
    const subcategory = resolveNonAcademicSubcategoryLabel(prefs);
    const scheduleNotes = buildNonAcademicScheduleNotes(prefs, options);
    const locationParts = [prefs.areaCode, prefs.address]
      .map((s) => s.trim())
      .filter(Boolean);

    return {
      category: categoryId,
      subcategory,
      mode,
      scheduleType: "later",
      requestTrack: "non-academic",
      goals: prefs.goals,
      currentLevel: prefs.currentLevel ?? undefined,
      learningPreferences: prefs.learningPreferences,
      additionalSkills: prefs.additionalSkills
        .map((id) => getNonAcademicSubcategoryLabel(categoryId, id) ?? id)
        .filter(Boolean),
      ...(prefs.otherSkillText.trim()
        ? { otherDescription: prefs.otherSkillText.trim().slice(0, 512) }
        : {}),
      ...(scheduleNotes ? { preferredSchedule: scheduleNotes } : {}),
      ...(mode === "offline" && locationParts.length
        ? { locationPreference: locationParts.join(" — ") }
        : {}),
      ...(mode === "offline" ? { offlineVenueType: "AT_MENTOR" as const } : {}),
    };
  }

  const primaryField = prefs.fields[0] ?? null;
  const mapped = mapAcademicFieldToCategory(primaryField);
  if (!mapped) return null;

  const focusParts = prefs.fields.map((id) => {
    const grade = gradeLabel(prefs.fieldGrades[id]);
    return grade ? `${fieldLabel(id)} (${grade})` : fieldLabel(id);
  });

  const primaryGrade = gradeLabel(prefs.fieldGrades[primaryField ?? ""]);
  const scheduleBits = [
    options?.mentorName ? `Preferred mentor: ${options.mentorName}` : null,
    options?.mentorId ? `Mentor ref: ${options.mentorId}` : null,
    focusParts.length ? `Focus: ${focusParts.join(", ")}` : null,
    prefs.intent === "exam" && prefs.exam
      ? `Exam: ${examLabel(prefs.exam)}`
      : null,
    prefs.intent === "casual" ? "Goal: understand subject casually" : null,
    prefs.mode === "both" ? "Open to online and offline" : null,
  ].filter(Boolean);

  const locationParts = [prefs.areaCode, prefs.address]
    .map((s) => s.trim())
    .filter(Boolean);

  return {
    category: mapped.categoryId,
    subcategory: primaryGrade ?? mapped.subcategoryId,
    mode,
    scheduleType: "later",
    requestTrack: "academic",
    ...(scheduleBits.length
      ? { preferredSchedule: scheduleBits.join(" · ") }
      : {}),
    ...(mode === "offline" && locationParts.length
      ? { locationPreference: locationParts.join(" — ") }
      : {}),
    ...(mode === "offline" ? { offlineVenueType: "AT_MENTOR" as const } : {}),
  };
}

/** @deprecated Use mapAcademicFieldToCategory — kept for any lingering imports */
export function mapFieldToCategory(field: string | null): {
  categoryId: string;
  subcategoryId: string;
} | null {
  if (!field) return null;
  const na = NON_ACADEMIC_FIELDS.find((f) => f.id === field);
  if (na) {
    return { categoryId: field, subcategoryId: "general" };
  }
  return mapAcademicFieldToCategory(field);
}
