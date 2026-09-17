import type { CreateLearningRequestPayload } from "@/types";
import type { FindMentorPrefs } from "@/lib/findMentorPrefs";
import {
  ACADEMIC_FIELDS,
  GRADE_OPTIONS,
  NON_ACADEMIC_FIELDS,
} from "@/constants/findMentorOptions";

/** Map find-mentor quiz fields onto API category/subcategory buckets. */
export function mapFieldToCategory(field: string | null): {
  categoryId: string;
  subcategoryId: string;
} | null {
  if (!field) return null;
  const codingLike = ["coding", "computer-science", "web-development"];
  if (codingLike.includes(field)) {
    return { categoryId: "technology", subcategoryId: "web-development" };
  }
  if (["music", "art", "languages", "fitness", "sports"].includes(field)) {
    return { categoryId: "design", subcategoryId: "content-writing" };
  }
  return { categoryId: "career", subcategoryId: "interview-prep" };
}

function fieldLabel(fieldId: string): string {
  const all = [...ACADEMIC_FIELDS, ...NON_ACADEMIC_FIELDS];
  return all.find((f) => f.id === fieldId)?.label ?? fieldId;
}

function gradeLabel(gradeId: string | undefined): string | null {
  if (!gradeId) return null;
  return GRADE_OPTIONS.find((g) => g.id === gradeId)?.label ?? gradeId;
}

/**
 * Build a learning-request payload from guest quiz prefs + optional mentor label.
 */
export function buildLearningRequestFromPrefs(
  prefs: FindMentorPrefs,
  options?: { mentorName?: string; mentorId?: string }
): CreateLearningRequestPayload | null {
  const primaryField = prefs.fields[0] ?? null;
  const mapped = mapFieldToCategory(primaryField);
  if (!mapped) return null;

  const mode: "online" | "offline" =
    prefs.mode === "offline" ? "offline" : "online";

  const focusParts = prefs.fields.map((id) => {
    const grade = gradeLabel(prefs.fieldGrades[id]);
    return grade ? `${fieldLabel(id)} (${grade})` : fieldLabel(id);
  });

  const scheduleBits = [
    options?.mentorName ? `Preferred mentor: ${options.mentorName}` : null,
    options?.mentorId ? `Mentor ref: ${options.mentorId}` : null,
    focusParts.length ? `Focus: ${focusParts.join(", ")}` : null,
    prefs.intent === "exam" && prefs.exam ? `Exam: ${prefs.exam}` : null,
    prefs.intent === "casual" ? "Goal: understand subject casually" : null,
    prefs.mode === "both" ? "Open to online and offline" : null,
  ].filter(Boolean);

  const locationParts = [prefs.areaCode, prefs.address]
    .map((s) => s.trim())
    .filter(Boolean);

  return {
    category: mapped.categoryId,
    subcategory: mapped.subcategoryId,
    mode,
    scheduleType: "later",
    ...(scheduleBits.length
      ? { preferredSchedule: scheduleBits.join(" · ") }
      : {}),
    ...(mode === "offline" && locationParts.length
      ? { locationPreference: locationParts.join(" — ") }
      : {}),
    ...(mode === "offline" ? { offlineVenueType: "AT_MENTOR" as const } : {}),
  };
}
