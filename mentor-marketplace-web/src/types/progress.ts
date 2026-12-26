import type { QuizTopicResult } from "@/types/quiz";

export type RatingKey = "attention" | "understanding" | "participation" | "homework" | "punctuality";
export type Ratings = Record<RatingKey, number>;

export interface QuizResult {
  id: number;
  subject: string;
  grade: string;
  chapter: string | null;
  topic: string | null;
  score: number;
  total: number;
  finishedAt: string;
}

export interface ClassResult {
  mentorName: string;
  classTime: string;
  ratings: Ratings;
  comment: string;
}

export interface Progress {
  /** First and last day, as YYYY-MM-DD in India time. */
  from: string;
  to: string;
  quizzes: { count: number; right: number; total: number; recent: QuizResult[]; topics: QuizTopicResult[] };
  tutor: {
    questions: number;
    days: { day: string; questions: number }[];
    recentQuestions: { question: string; askedAt: string }[];
  };
  feedback: { count: number; average: (Ratings & { overall: number }) | null; classes: ClassResult[] };
}

export interface PaymentRow {
  id: string;
  /** Null for a single class. */
  classCount: number | null;
  classTime: string | null;
  mentorName: string;
  amount: number;
  refunded: number;
  state: "DUE" | "PAID" | "PARTLY_REFUNDED" | "REFUNDED";
  date: string;
}

export interface Receipt {
  number: string;
  studentName: string;
  transactionId: string | null;
  payment: PaymentRow;
}

export interface FeedbackOverview {
  toRate: { bookingId: string; studentName: string; classTime: string }[];
  given: GivenFeedback[];
}

export interface GivenFeedback {
  bookingId: string;
  studentName: string;
  classTime: string;
  ratings: Ratings;
  comment: string;
  editable: boolean;
}

export interface LinkedParents {
  parents: { id: number; name: string; phone: string }[];
  limit: number;
  canRemove: boolean;
}

export interface Child {
  id: string;
  name: string;
}
