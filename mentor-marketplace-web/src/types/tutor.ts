export interface TutorAccess {
  /** False until the AI provider is set up on the server. */
  available: boolean;
  unlocked: boolean;
  accessUntil: string | null;
  dailyLimit: number;
  remainingToday: number;
}

export interface TutorTurn {
  id: number;
  question: string;
  answer: string;
  createdAt: string;
}

export interface TutorAnswer {
  turn: TutorTurn;
  remainingToday: number;
}
