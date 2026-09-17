import type { LucideIcon } from "lucide-react";
import {
  BookOpen,
  Brain,
  Code2,
  Dumbbell,
  FlaskConical,
  Languages,
  Music,
  Palette,
  Sigma,
  Trophy,
} from "lucide-react";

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

export const NON_ACADEMIC_FIELDS: FieldOption[] = [
  { id: "music", label: "Music", icon: Music, hint: "Vocals & instruments" },
  { id: "fitness", label: "Fitness", icon: Dumbbell, hint: "Strength & yoga" },
  { id: "coding", label: "Coding", icon: Code2, hint: "Python to web" },
  { id: "art", label: "Art & Design", icon: Palette, hint: "Drawing & digital" },
  { id: "languages", label: "Languages", icon: Languages, hint: "Speak with confidence" },
  { id: "sports", label: "Sports", icon: Trophy, hint: "Skill & strategy" },
];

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

export type DummyMentor = {
  id: string;
  name: string;
  photo: string;
  rating: number;
  reviews: number;
  qualifications: string[];
  subjects: string[];
  mode: ("online" | "offline")[];
  rate: number;
};

/** Placeholder mentors shown after the guest quiz — replace with API later. */
export const DUMMY_MATCHED_MENTORS: DummyMentor[] = [
  {
    id: "demo-mentor-anita",
    name: "Dr. Anita Verma",
    photo:
      "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=240&h=240&fit=crop&auto=format&q=80",
    rating: 4.9,
    reviews: 127,
    qualifications: [
      "Ph.D. Organic Chemistry — IIT Delhi",
      "8 years teaching experience",
      "JEE Advanced mentor",
    ],
    subjects: ["Chemistry", "JEE Prep"],
    mode: ["online", "offline"],
    rate: 600,
  },
  {
    id: "demo-mentor-vikram",
    name: "Vikram Singh",
    photo:
      "https://images.unsplash.com/photo-1560250097-0b93528c311a?w=240&h=240&fit=crop&auto=format&q=80",
    rating: 4.8,
    reviews: 89,
    qualifications: [
      "M.Sc. Mathematics — IIT Bombay",
      "5 years 1:1 mentoring",
      "Board & Olympiad specialist",
    ],
    subjects: ["Mathematics", "Statistics"],
    mode: ["online", "offline"],
    rate: 500,
  },
  {
    id: "demo-mentor-priya",
    name: "Priya Nair",
    photo:
      "https://images.unsplash.com/photo-1580489944761-15a19d654956?w=240&h=240&fit=crop&auto=format&q=80",
    rating: 4.7,
    reviews: 63,
    qualifications: [
      "B.Tech Computer Science — NIT Trichy",
      "4 years industry + teaching",
      "Python, DSA & web foundations",
    ],
    subjects: ["Coding", "Python", "DSA"],
    mode: ["online"],
    rate: 450,
  },
  {
    id: "demo-mentor-arjun",
    name: "Arjun Mehta",
    photo:
      "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=240&h=240&fit=crop&auto=format&q=80",
    rating: 4.8,
    reviews: 54,
    qualifications: [
      "Grade 8 Trinity College London (Guitar)",
      "6 years music coaching",
      "Online & home sessions",
    ],
    subjects: ["Music", "Guitar"],
    mode: ["online", "offline"],
    rate: 400,
  },
];
