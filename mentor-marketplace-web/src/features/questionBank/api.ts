import { endpoints, httpClient } from "@/services/api";

export type Difficulty = "EASY" | "MEDIUM" | "HARD";
export type QuestionType = "MULTIPLE_CHOICE" | "SHORT_ANSWER" | "LONG_ANSWER";
export type ReviewStatus = "DRAFT" | "APPROVED" | "REJECTED";

export interface BankStatus {
  aiReady: boolean;
  waitingFiles: number;
  waitingPages: number;
}

export interface Material {
  id: number;
  fileName: string;
  subject: string;
  grade: string;
  pageCount: number;
  pagesDone: number;
  skippedPages: string;
  status: "WAITING" | "QUEUED" | "DONE" | "FAILED";
  problem: string | null;
  questions: number;
  createdAt: string;
}

export interface Place {
  subject: string;
  grade: string;
  chapter: string;
  topic: string;
  subtopic: string;
}

export interface PlaceCount extends Place {
  difficulty: Difficulty;
  status: ReviewStatus;
  total: number;
}

export interface QuestionEdit extends Place {
  difficulty: Difficulty;
  type: QuestionType;
  text: string;
  options: string[];
  /** Positions in `options`, from 0. */
  correctOptions: number[];
  answer: string;
  explanation: string;
  needsFigure: boolean;
  status: ReviewStatus;
}

export interface BankQuestion extends QuestionEdit {
  id: number;
  materialId: number | null;
  fileName: string | null;
  sourcePage: number;
  answerSource: "DOCUMENT" | "AI" | "ADMIN";
  missingForApproval: string | null;
}

/** An empty string means "questions with this left blank"; leave a field out for all. */
export type QuestionFilter = Partial<Place> & {
  difficulty?: Difficulty;
  status?: ReviewStatus;
  materialId?: number;
  search?: string;
};

export interface Paged<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
}

export async function fetchBankStatus(): Promise<BankStatus> {
  return (await httpClient.get<BankStatus>(endpoints.adminQuestionBankStatus)).data;
}

export async function fetchPlaces(): Promise<PlaceCount[]> {
  return (await httpClient.get<PlaceCount[]>(endpoints.adminQuestionBankPlaces)).data;
}

/** `page` starts at 1. */
export async function fetchMaterials(page: number, size: number): Promise<Paged<Material>> {
  const { data } = await httpClient.get<Paged<Material>>(endpoints.adminQuestionBankMaterials, {
    params: { page: page - 1, size },
  });
  return data;
}

export async function uploadMaterial(
  file: File,
  subject: string,
  grade: string,
  onProgress: (percent: number) => void
): Promise<void> {
  const form = new FormData();
  form.append("file", file);
  form.append("subject", subject);
  form.append("grade", grade);
  await httpClient.post(endpoints.adminQuestionBankMaterials, form, {
    timeout: 15 * 60_000,
    onUploadProgress: (e) => {
      if (e.total) onProgress(Math.round((e.loaded / e.total) * 100));
    },
  });
}

export async function startMaterial(id: number): Promise<void> {
  await httpClient.post(endpoints.adminQuestionBankMaterialAction(id, "start"));
}

export async function stopMaterial(id: number): Promise<void> {
  await httpClient.post(endpoints.adminQuestionBankMaterialAction(id, "stop"));
}

export async function startAllMaterials(): Promise<void> {
  await httpClient.post(endpoints.adminQuestionBankStartAll);
}

export async function deleteMaterial(id: number): Promise<void> {
  await httpClient.delete(endpoints.adminQuestionBankMaterial(id));
}

/** Opens the PDF in a new tab. The tab is opened first, or the browser blocks it as a pop-up. */
export async function openMaterial(id: number, page?: number): Promise<void> {
  const tab = window.open("", "_blank");
  try {
    const { data } = await httpClient.get<Blob>(
      endpoints.adminQuestionBankMaterialAction(id, "file"),
      { responseType: "blob", timeout: 5 * 60_000 }
    );
    const url = URL.createObjectURL(data);
    if (tab) tab.location.href = page ? `${url}#page=${page}` : url;
    window.setTimeout(() => URL.revokeObjectURL(url), 10 * 60_000);
  } catch (error) {
    tab?.close();
    throw error;
  }
}

export interface ImportResult {
  added: number;
  alreadyInBank: number;
  problems: { row: number; problem: string }[];
}

export async function importQuestions(file: File, approve: boolean): Promise<ImportResult> {
  const form = new FormData();
  form.append("file", file);
  form.append("approve", String(approve));
  const { data } = await httpClient.post<ImportResult>(endpoints.adminQuestionBankImport, form, {
    timeout: 5 * 60_000,
  });
  return data;
}

export async function fetchQuestions(
  filter: QuestionFilter,
  page: number,
  size: number
): Promise<Paged<BankQuestion>> {
  const { data } = await httpClient.get<Paged<BankQuestion>>(endpoints.adminQuestionBankQuestions, {
    params: { ...filter, page: page - 1, size },
  });
  return data;
}

export async function saveQuestion(id: number, edit: QuestionEdit): Promise<void> {
  await httpClient.put(endpoints.adminQuestionBankQuestion(id), edit);
}

export async function reviewQuestions(
  ids: number[],
  status: ReviewStatus
): Promise<{ changed: number; incomplete: number }> {
  return (await httpClient.post(endpoints.adminQuestionBankReview, { ids, status })).data;
}
