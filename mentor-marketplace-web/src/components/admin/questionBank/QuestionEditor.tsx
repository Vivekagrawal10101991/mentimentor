import { useState, type FormEvent } from "react";
import {
  saveQuestion,
  type BankQuestion,
  type Difficulty,
  type Place,
  type QuestionEdit,
  type QuestionType,
  type ReviewStatus,
} from "@/features/questionBank/api";
import { normalizeApiError } from "@/lib/apiError";
import { inputClass, labelClass, plainButton, primaryButton } from "./styles";

const PLACES: { key: keyof Place; label: string; required?: boolean }[] = [
  { key: "subject", label: "Subject", required: true },
  { key: "grade", label: "Class or exam" },
  { key: "chapter", label: "Chapter", required: true },
  { key: "topic", label: "Topic" },
  { key: "subtopic", label: "Subtopic" },
];

export function QuestionEditor({
  question,
  onClose,
  onSaved,
}: {
  question: BankQuestion;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [edit, setEdit] = useState<QuestionEdit>({
    subject: question.subject,
    grade: question.grade,
    chapter: question.chapter,
    topic: question.topic,
    subtopic: question.subtopic,
    difficulty: question.difficulty,
    type: question.type,
    text: question.text,
    options: question.options,
    correctOptions: question.correctOptions,
    answer: question.answer,
    explanation: question.explanation,
    needsFigure: question.needsFigure,
    status: question.status,
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const set = (change: Partial<QuestionEdit>) => setEdit((e) => ({ ...e, ...change }));

  async function save(status: ReviewStatus) {
    setSaving(true);
    setError(null);
    try {
      await saveQuestion(question.id, { ...edit, status });
      onSaved();
    } catch (e) {
      setError(normalizeApiError(e));
      setSaving(false);
    }
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const button = (event.nativeEvent as SubmitEvent).submitter as HTMLButtonElement | null;
    void save(button?.value === "approve" ? "APPROVED" : edit.status);
  }

  function removeOption(index: number) {
    set({
      options: edit.options.filter((_, i) => i !== index),
      correctOptions: edit.correctOptions.filter((n) => n !== index).map((n) => (n > index ? n - 1 : n)),
    });
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/40" />
      <form
        role="dialog"
        aria-modal="true"
        aria-label="Edit question"
        onSubmit={submit}
        className="relative z-10 flex max-h-full w-full max-w-2xl flex-col rounded-lg border border-zinc-200 bg-white shadow-xl"
      >
        <h2 className="border-b border-zinc-200 px-5 py-3 text-base font-semibold text-zinc-900">Edit question</h2>
        <div className="space-y-4 overflow-y-auto px-5 py-4">
          <label className="block">
            <span className={labelClass}>Question</span>
            <textarea className={inputClass} rows={4} required maxLength={10000} value={edit.text} onChange={(e) => set({ text: e.target.value })} />
          </label>
          <div className="grid gap-3 sm:grid-cols-2">
            <label>
              <span className={labelClass}>Type</span>
              <select className={inputClass} value={edit.type} onChange={(e) => set({ type: e.target.value as QuestionType })}>
                <option value="MULTIPLE_CHOICE">Multiple choice</option>
                <option value="SHORT_ANSWER">Short answer</option>
                <option value="LONG_ANSWER">Long answer</option>
              </select>
            </label>
            <label>
              <span className={labelClass}>Difficulty</span>
              <select className={inputClass} value={edit.difficulty} onChange={(e) => set({ difficulty: e.target.value as Difficulty })}>
                <option value="EASY">Easy</option>
                <option value="MEDIUM">Medium</option>
                <option value="HARD">Hard</option>
              </select>
            </label>
            {PLACES.map(({ key, label, required }) => (
              <label key={key}>
                <span className={labelClass}>{label}</span>
                <input
                  className={inputClass}
                  required={required}
                  maxLength={key === "subject" || key === "grade" ? 120 : 200}
                  value={edit[key]}
                  onChange={(e) => set({ [key]: e.target.value })}
                />
              </label>
            ))}
          </div>
          {edit.type === "MULTIPLE_CHOICE" ? (
            <fieldset className="space-y-2">
              <legend className={labelClass}>Options (tick every correct one)</legend>
              {edit.options.map((option, i) => (
                <div key={i} className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    className="h-4 w-4"
                    aria-label={`Option ${i + 1} is correct`}
                    checked={edit.correctOptions.includes(i)}
                    onChange={(e) =>
                      set({
                        correctOptions: e.target.checked
                          ? [...edit.correctOptions, i]
                          : edit.correctOptions.filter((n) => n !== i),
                      })
                    }
                  />
                  <input
                    className={inputClass}
                    aria-label={`Option ${i + 1}`}
                    required
                    maxLength={2000}
                    value={option}
                    onChange={(e) => set({ options: edit.options.map((o, n) => (n === i ? e.target.value : o)) })}
                  />
                  <button type="button" className={plainButton} onClick={() => removeOption(i)}>
                    Remove
                  </button>
                </div>
              ))}
              {edit.options.length < 10 && (
                <button type="button" className={plainButton} onClick={() => set({ options: [...edit.options, ""] })}>
                  Add option
                </button>
              )}
            </fieldset>
          ) : (
            <label className="block">
              <span className={labelClass}>Answer</span>
              <textarea className={inputClass} rows={3} maxLength={10000} value={edit.answer} onChange={(e) => set({ answer: e.target.value })} />
            </label>
          )}
          <label className="block">
            <span className={labelClass}>Explanation</span>
            <textarea className={inputClass} rows={3} maxLength={10000} value={edit.explanation} onChange={(e) => set({ explanation: e.target.value })} />
          </label>
          <label className="flex items-center gap-2 text-sm text-zinc-700">
            <input type="checkbox" className="h-4 w-4" checked={edit.needsFigure} onChange={(e) => set({ needsFigure: e.target.checked })} />
            Can't be answered without a picture from the PDF
          </label>
          {error && (
            <p role="alert" className="text-sm text-rose-700">
              {error}
            </p>
          )}
        </div>
        <div className="flex flex-wrap justify-end gap-2 border-t border-zinc-200 px-5 py-3">
          <button type="button" className={plainButton} disabled={saving} onClick={onClose}>
            Cancel
          </button>
          <button type="submit" value="save" className={plainButton} disabled={saving}>
            Save
          </button>
          {edit.status !== "APPROVED" && (
            <button type="submit" value="approve" className={primaryButton} disabled={saving}>
              Save and approve
            </button>
          )}
        </div>
      </form>
    </div>
  );
}
