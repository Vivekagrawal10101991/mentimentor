import type { LucideIcon } from "lucide-react";
import {
  BookOpen,
  Brain,
  Code2,
  FlaskConical,
  Languages,
  Sigma,
} from "lucide-react";
import { NON_ACADEMIC_CATEGORIES } from "@/constants/nonAcademicCatalog";

export type FieldOption = {
  id: string;
  label: string;
  icon: LucideIcon;
  hint?: string;
};

export const ACADEMIC_FIELDS: FieldOption[] = [
  { id: "mathematics", label: "Mathematics", icon: Sigma, hint: "School to JEE" },
  { id: "physics", label: "Physics", icon: Brain, hint: "Concepts & exams" },
  { id: "chemistry", label: "Chemistry", icon: FlaskConical, hint: "Organic to physical" },
  { id: "biology", label: "Biology", icon: BookOpen, hint: "NEET & school" },
  { id: "english", label: "English", icon: Languages, hint: "Grammar & writing" },
  { id: "computer-science", label: "Computer Science", icon: Code2, hint: "School CS & coding" },
];

/** Derived from nonAcademicCatalog — do not duplicate category lists elsewhere. */
export const NON_ACADEMIC_FIELDS: FieldOption[] = NON_ACADEMIC_CATEGORIES.map(
  (c) => ({
    id: c.id,
    label: c.label,
    icon: c.icon,
    hint: c.hint,
  })
);

export const GRADE_OPTIONS = [
  { id: "class-6-8", label: "Class 6–8" },
  { id: "class-9-10", label: "Class 9–10" },
  { id: "class-11-12", label: "Class 11–12" },
  { id: "undergraduate", label: "Undergraduate" },
  { id: "graduate", label: "Graduate / Professional" },
  { id: "other", label: "Other / Flexible" },
];

export const EXAM_OPTIONS = [
  { id: "jee", label: "JEE (Main / Advanced)" },
  { id: "neet", label: "NEET" },
  { id: "boards", label: "Board exams" },
  { id: "olympiad", label: "Olympiad / NTSE" },
  { id: "cuet", label: "CUET / Entrance" },
  { id: "other-exam", label: "Other exam" },
];

/** Card model for find-mentor match results (mapped from live search). */
export type MatchedMentor = {
  id: string;
  name: string;
  photo: string;
  rating: number;
  reviews: number;
  qualifications: string[];
  subjects: string[];
  mode: ("online" | "offline")[];
  rate: number;
  /** When set, card can deep-link to showcase */
  showcase?: boolean;
  matchType?: string | null;
  matchReason?: string | null;
  specializations?: string[];
  supportedAcademicLevels?: string[];
  subjectLabel?: string;
};

/** @deprecated Use {@link MatchedMentor} */
export type DummyMentor = MatchedMentor;
