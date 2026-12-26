import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { Check, X } from "lucide-react";
import { MobileHeader } from "@/components/ui/mobile-header";
import { useRequireAuth } from "@/hooks/useRequireAuth";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type { QuizItem, QuizView } from "@/types/quiz";

const plainButton =
  "rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm font-semibold text-slate-700 transition hover:border-slate-400 disabled:opacity-40";
const mainButton =
  "rounded-xl bg-[#243B8F] px-4 py-3 text-sm font-semibold text-white transition hover:bg-[#101A5C] disabled:opacity-50";

/** Answers so far survive a page refresh. Keys starting with mm_ are cleared at sign-out. */
const draftKey = (id: string) => `mm_quiz_${id}`;

function loadDraft(id: string, items: QuizItem[]): number[][] {
  try {
    const saved = JSON.parse(sessionStorage.getItem(draftKey(id)) ?? "null") as unknown;
    if (Array.isArray(saved) && saved.length === items.length && saved.every(Array.isArray)) {
      return saved as number[][];
    }
  } catch {
    /* start fresh */
  }
  return items.map(() => []);
}

function saveDraft(id: string, answers: number[][] | null): void {
  try {
    if (answers) sessionStorage.setItem(draftKey(id), JSON.stringify(answers));
    else sessionStorage.removeItem(draftKey(id));
  } catch {
    /* the quiz still works without it */
  }
}

export function QuizPage() {
  const allowed = useRequireAuth();
  const { quizId = "" } = useParams();
  const [quiz, setQuiz] = useState<QuizView | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!allowed) return;
    let cancelled = false;
    setQuiz(null);
    setError(null);
    httpClient
      .get<QuizView>(endpoints.quizById(encodeURIComponent(quizId)))
      .then((res) => {
        if (!cancelled) setQuiz(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, [allowed, quizId]);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <MobileHeader title={quiz?.summary.topic || quiz?.summary.chapter || quiz?.summary.subject || "Quiz"} showBack />
      <main className="mx-auto w-full max-w-2xl flex-1 space-y-4 px-4 py-5">
        {!quiz && !error ? <p className="text-sm text-slate-500">Loading your quiz…</p> : null}
        {error ? <ErrorNote text={error} /> : null}
        {quiz && quiz.summary.score === null ? <Questions id={quizId} quiz={quiz} onFinished={setQuiz} /> : null}
        {quiz && quiz.summary.score !== null ? <Result quiz={quiz} score={quiz.summary.score} /> : null}
      </main>
    </div>
  );
}

function Questions({ id, quiz, onFinished }: { id: string; quiz: QuizView; onFinished: (quiz: QuizView) => void }) {
  const [answers, setAnswers] = useState(() => loadDraft(id, quiz.items));
  const [index, setIndex] = useState(() => {
    const next = answers.findIndex((a) => a.length === 0);
    return next === -1 ? 0 : next;
  });
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const heading = useRef<HTMLLegendElement>(null);

  const item = quiz.items[index];
  const last = index === quiz.items.length - 1;
  const unanswered = answers.filter((a) => a.length === 0).length;

  function choose(option: number) {
    const current = answers[index];
    const picked = !item.severalCorrect
      ? [option]
      : current.includes(option)
        ? current.filter((n) => n !== option)
        : [...current, option];
    const next = answers.map((a, i) => (i === index ? picked : a));
    setAnswers(next);
    saveDraft(id, next);
  }

  function go(to: number) {
    setIndex(to);
    window.scrollTo(0, 0);
    heading.current?.focus();
  }

  async function finish() {
    if (
      unanswered > 0 &&
      !window.confirm(`${unanswered} question${unanswered === 1 ? " is" : "s are"} not answered. Finish anyway?`)
    ) {
      return;
    }
    setSending(true);
    setError(null);
    try {
      const { data } = await httpClient.post<QuizView>(endpoints.quizFinish(encodeURIComponent(id)), { answers });
      saveDraft(id, null);
      window.scrollTo(0, 0);
      onFinished(data);
    } catch (e) {
      setError(normalizeApiError(e));
      setSending(false);
    }
  }

  return (
    <>
      <div
        role="progressbar"
        aria-label="Questions answered"
        aria-valuemin={0}
        aria-valuemax={quiz.items.length}
        aria-valuenow={quiz.items.length - unanswered}
        className="h-2 overflow-hidden rounded-full bg-slate-200"
      >
        <div
          className="h-full rounded-full bg-[#243B8F] transition-[width]"
          style={{ width: `${((quiz.items.length - unanswered) / quiz.items.length) * 100}%` }}
        />
      </div>
      <fieldset className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
        <legend ref={heading} tabIndex={-1} className="sr-only">
          Question {index + 1} of {quiz.items.length}: {item.text}
        </legend>
        <p aria-hidden className="mb-2 text-sm font-medium text-slate-500">
          Question {index + 1} of {quiz.items.length}
        </p>
        <p aria-hidden className="whitespace-pre-wrap break-words text-base font-medium text-slate-900">
          {item.text}
        </p>
        {item.severalCorrect ? (
          <p className="mt-2 text-sm text-slate-600">More than one option is correct. Pick all of them.</p>
        ) : null}
        <div className="mt-4 space-y-2">
          {item.options.map((option, n) => {
            const picked = answers[index].includes(n);
            return (
              <label
                key={`${index}-${n}`}
                className={`flex cursor-pointer items-start gap-3 rounded-xl border px-4 py-3 text-sm transition ${
                  picked ? "border-[#243B8F] bg-[#243B8F]/5 text-[#101A5C]" : "border-slate-200 hover:border-slate-400"
                }`}
              >
                <input
                  type={item.severalCorrect ? "checkbox" : "radio"}
                  name={`question-${index}`}
                  checked={picked}
                  disabled={sending}
                  onChange={() => choose(n)}
                  className="mt-0.5 h-4 w-4 accent-[#243B8F]"
                />
                <span className="min-w-0 whitespace-pre-wrap break-words">{option}</span>
              </label>
            );
          })}
        </div>
      </fieldset>
      {error ? <ErrorNote text={error} /> : null}
      <div className="grid grid-cols-2 gap-3">
        <button type="button" className={plainButton} disabled={index === 0 || sending} onClick={() => go(index - 1)}>
          Previous
        </button>
        {last ? (
          <button type="button" className={mainButton} disabled={sending} onClick={() => void finish()}>
            {sending ? "Marking…" : "Finish quiz"}
          </button>
        ) : (
          <button type="button" className={mainButton} onClick={() => go(index + 1)}>
            Next
          </button>
        )}
      </div>
    </>
  );
}

function Result({ quiz, score }: { quiz: QuizView; score: number }) {
  const navigate = useNavigate();
  return (
    <>
      <section className="rounded-2xl bg-[#101A5C] p-6 text-center text-white">
        <h2 className="text-sm font-medium text-white/80">Your score</h2>
        <p className="mt-1 text-4xl font-semibold">
          {score} of {quiz.items.length}
        </p>
        <p className="mt-2 text-sm text-white/80">
          {score === quiz.items.length
            ? "Everything right. Try a harder quiz next."
            : "Go through the ones you missed below, and ask your mentor about any that are still unclear."}
        </p>
        <button
          type="button"
          onClick={() => navigate("/quizzes")}
          className="mt-4 rounded-xl bg-[#DFFF2F] px-4 py-2.5 text-sm font-semibold text-[#101A5C] transition hover:bg-[#cdf01a]"
        >
          Back to quizzes
        </button>
      </section>
      <ol className="space-y-3">
        {quiz.items.map((item, i) => (
          <li key={i} className="rounded-2xl border border-[#243B8F]/15 bg-white p-5 text-sm">
            <p className={`mb-2 flex items-center gap-1.5 font-medium ${item.right ? "text-emerald-700" : "text-rose-700"}`}>
              {item.right ? <Check className="h-4 w-4" aria-hidden /> : <X className="h-4 w-4" aria-hidden />}
              Question {i + 1}: {item.right ? "right" : item.chosen?.length ? "wrong" : "not answered"}
            </p>
            <p className="whitespace-pre-wrap break-words font-medium text-slate-900">{item.text}</p>
            <ul className="mt-3 space-y-1.5">
              {item.options.map((option, n) => {
                const correct = item.correctOptions?.includes(n);
                const chosen = item.chosen?.includes(n);
                const note = joinNotes(chosen && "your answer", correct && "correct");
                return (
                  <li
                    key={n}
                    className={`rounded-lg px-3 py-2 ${
                      correct ? "bg-emerald-50 text-emerald-900" : chosen ? "bg-rose-50 text-rose-900" : "text-slate-700"
                    }`}
                  >
                    {option}
                    {note ? <span className="font-medium"> ({note})</span> : null}
                  </li>
                );
              })}
            </ul>
            {item.explanation ? (
              <p className="mt-3 whitespace-pre-wrap break-words text-slate-600">{item.explanation}</p>
            ) : null}
          </li>
        ))}
      </ol>
    </>
  );
}

function joinNotes(...notes: (string | false | undefined)[]): string {
  return notes.filter(Boolean).join(", ");
}

function ErrorNote({ text }: { text: string }) {
  return (
    <p role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
      {text}
    </p>
  );
}
