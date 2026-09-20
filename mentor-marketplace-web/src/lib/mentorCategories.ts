/**
 * Shared academic / non-academic category IDs — keep in sync with backend MentorTrack.
 */
import {
  LEGACY_NON_ACADEMIC_CATEGORY_IDS,
  NON_ACADEMIC_CATEGORY_IDS as CATALOG_NON_ACADEMIC_IDS,
} from "@/constants/nonAcademicCatalog";

export const ACADEMIC_CATEGORY_IDS = [
  "mathematics",
  "physics",
  "chemistry",
  "biology",
  "english",
  "computer-science",
] as const;

/** Active catalog + legacy IDs still present on older mentor profiles. */
export const NON_ACADEMIC_CATEGORY_IDS = [
  ...CATALOG_NON_ACADEMIC_IDS,
  ...LEGACY_NON_ACADEMIC_CATEGORY_IDS,
] as const;

const NON_ACADEMIC_ID_SET = new Set<string>(NON_ACADEMIC_CATEGORY_IDS);

export function isAcademicCategoryId(id: string): boolean {
  return (ACADEMIC_CATEGORY_IDS as readonly string[]).includes(id);
}

export function isNonAcademicCategoryId(id: string): boolean {
  return NON_ACADEMIC_ID_SET.has(id) || !isAcademicCategoryId(id);
}

/**
 * Non-academic track when only skill categories are selected (no academic subjects).
 * Mixed selections follow the academic onboarding path.
 */
export function isNonAcademicOnlyTrack(
  selectedSubjects: string[],
  selectedSkills: string[]
): boolean {
  return selectedSubjects.length === 0 && selectedSkills.length > 0;
}

export function isNonAcademicOnlyFromCategories(
  categories: string[] | null | undefined
): boolean {
  if (!categories?.length) return false;
  const hasAcademic = categories.some((c) => isAcademicCategoryId(c));
  if (hasAcademic) return false;
  return categories.some(
    (c) => NON_ACADEMIC_ID_SET.has(c) || !isAcademicCategoryId(c)
  );
}
