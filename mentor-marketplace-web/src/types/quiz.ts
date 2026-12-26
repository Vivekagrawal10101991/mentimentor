export type QuizDifficulty = "EASY" | "MEDIUM" | "HARD";

export interface QuizAccess {
  /** False until the admin has approved some multiple-choice questions. */
  available: boolean;
  unlocked: boolean;
}

export interface QuizPlace {
  subject: string;
  grade: string;
  chapter: string;
  topic: string;
  difficulty: QuizDifficulty;
  total: number;
}

export interface QuizSummary {
  id: number;
  subject: string;
  grade: string;
  /** Null when the quiz is a mix. */
  chapter: string | null;
  topic: string | null;
  difficulty: QuizDifficulty | null;
  /** Null until the quiz is finished. */
  score: number | null;
  total: number;
  createdAt: string;
}

export interface QuizTopicResult {
  subject: string;
  grade: string;
  chapter: string;
  topic: string;
  right: number;
  total: number;
}

export interface QuizOverview {
  places: QuizPlace[];
  recent: QuizSummary[];
  topics: QuizTopicResult[];
}

export interface QuizStart {
  subject: string;
  grade: string;
  chapter?: string;
  topic?: string;
  difficulty?: QuizDifficulty;
  size: number;
}

export interface QuizItem {
  chapter: string;
  topic: string;
  difficulty: QuizDifficulty;
  text: string;
  options: string[];
  severalCorrect: boolean;
  /** This and the fields below are null until the quiz is finished. */
  correctOptions: number[] | null;
  chosen: number[] | null;
  right: boolean | null;
  explanation: string | null;
}

export interface QuizView {
  summary: QuizSummary;
  items: QuizItem[];
}
