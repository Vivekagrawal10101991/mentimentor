import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Lock } from "lucide-react";
import { MobileHeader } from "@/components/ui/mobile-header";
import { useRequireAuth } from "@/hooks/useRequireAuth";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type {
  QuizAccess,
  QuizDifficulty,
  QuizOverview,
  QuizPlace,
  QuizStart,
  QuizSummary,
  QuizView,
} from "@/types/quiz";

const SIZES = [5, 10, 20];
const SHOWN_TOPICS = 5;
const DIFFICULTIES: { value: QuizDifficulty; label: string }[] = [
  { value: "EASY", label: "Easy" },
  { value: "MEDIUM", label: "Medium" },
  { value: "HARD", label: "Hard" },
];
const ANY = "*";
const fieldClass =
  "w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-base text-slate-900 outline-none focus:border-[#243B8F]";
const cardClass = "rounded-2xl border border-[#243B8F]/15 bg-white p-5";

const joined = (...names: (string | null)[]) => names.filter(Boolean).join(", ");

function unique(names: string[]): string[] {
  return [...new Set(names)].sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));
}

export function QuizzesPage() {
  const allowed = useRequireAuth();
  const navigate = useNavigate();
  const [access, setAccess] = useState<QuizAccess | null>(null);
  const [overview, setOverview] = useState<QuizOverview | null>(null);
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!allowed) return;
    let cancelled = false;
    Promise.all([
      httpClient.get<QuizAccess>(endpoints.quizAccess),
      httpClient.get<QuizOverview>(endpoints.quizzes),
    ])
      .then(([accessRes, overviewRes]) => {
        if (cancelled) return;
        setAccess(accessRes.data);
        setOverview(overviewRes.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, [allowed]);

  async function start(choice: QuizStart) {
    setStarting(true);
    setError(null);
    try {
      const { data } = await httpClient.post<QuizView>(endpoints.quizzes, choice);
      navigate(`/quizzes/${data.summary.id}`);
    } catch (e) {
      setError(normalizeApiError(e));
      setStarting(false);
    }
  }

  const ready = access?.unlocked && access.available;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <MobileHeader title="Quizzes" showBack />
      <main className="mx-auto w-full max-w-2xl flex-1 space-y-4 px-4 py-5">
        {!access && !error ? <p className="text-sm text-slate-500">Loading quizzes…</p> : null}

        {access && !access.unlocked ? (
          <div className={`${cardClass} text-center`}>
            <Lock className="mx-auto mb-3 h-8 w-8 text-[#243B8F]" aria-hidden />
            <h2 className="mb-2 text-lg font-semibold text-[#101A5C]">Quizzes open with your classes</h2>
            <p className="mb-4 text-sm text-slate-600">
              Book and pay for a class on Mentimentor and practice quizzes are included. Paying a mentor
              outside Mentimentor doesn&apos;t unlock them.
            </p>
            <button
              type="button"
              onClick={() => navigate("/find-mentor")}
              className="rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C]"
            >
              Find a mentor
            </button>
          </div>
        ) : null}

        {access?.unlocked && !access.available ? (
          <p className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            Quizzes are included with your classes, but there are no questions yet. Please check back soon.
          </p>
        ) : null}

        {error ? (
          <p role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            {error}
          </p>
        ) : null}

        {ready && overview ? <NewQuizForm places={overview.places} busy={starting} onStart={start} /> : null}

        {overview && overview.topics.length > 0 ? (
          <section className={cardClass}>
            <h2 className="text-lg font-semibold text-[#101A5C]">Your topics</h2>
            <p className="mb-3 text-sm text-slate-600">From your recent quizzes, weakest first.</p>
            <ul className="divide-y divide-slate-100">
              {overview.topics.slice(0, SHOWN_TOPICS).map((t) => {
                const canPractise = overview.places.some(
                  (p) =>
                    p.subject === t.subject && p.grade === t.grade && p.chapter === t.chapter && p.topic === t.topic
                );
                return (
                  <li key={joined(t.subject, t.grade, t.chapter, t.topic)} className="flex items-center gap-3 py-3">
                    <div className="min-w-0 flex-1">
                      <p className="text-sm font-medium text-slate-900">{t.topic || t.chapter}</p>
                      <p className="text-xs text-slate-500">{joined(t.chapter, t.subject, t.grade)}</p>
                    </div>
                    <p className="text-sm text-slate-700">
                      {t.right} of {t.total} right
                    </p>
                    {ready && canPractise ? (
                      <button
                        type="button"
                        disabled={starting}
                        aria-label={`Practise ${t.topic || t.chapter}`}
                        onClick={() =>
                          void start({ subject: t.subject, grade: t.grade, chapter: t.chapter, topic: t.topic, size: 5 })
                        }
                        className="rounded-xl border border-[#243B8F]/30 px-3 py-2 text-sm font-medium text-[#243B8F] transition hover:border-[#243B8F] disabled:opacity-50"
                      >
                        Practise
                      </button>
                    ) : null}
                  </li>
                );
              })}
            </ul>
          </section>
        ) : null}

        {overview && overview.recent.length > 0 ? (
          <section className={cardClass}>
            <h2 className="mb-1 text-lg font-semibold text-[#101A5C]">Recent quizzes</h2>
            <ul className="divide-y divide-slate-100">
              {overview.recent.map((quiz) => (
                <RecentQuiz key={quiz.id} quiz={quiz} />
              ))}
            </ul>
          </section>
        ) : null}
      </main>
    </div>
  );
}

function RecentQuiz({ quiz }: { quiz: QuizSummary }) {
  return (
    <li>
      <Link to={`/quizzes/${quiz.id}`} className="flex items-center gap-3 py-3 hover:bg-slate-50">
        <span className="min-w-0 flex-1">
          <span className="block text-sm font-medium text-slate-900">
            {quiz.topic || quiz.chapter || `${quiz.subject}, all chapters`}
          </span>
          <span className="block text-xs text-slate-500">
            {joined(quiz.subject, quiz.grade, new Date(quiz.createdAt).toLocaleDateString())}
          </span>
        </span>
        <span className="text-sm font-medium text-[#243B8F]">
          {quiz.score === null ? "Continue" : `${quiz.score} of ${quiz.total}`}
        </span>
      </Link>
    </li>
  );
}

function NewQuizForm({
  places,
  busy,
  onStart,
}: {
  places: QuizPlace[];
  busy: boolean;
  onStart: (choice: QuizStart) => Promise<void>;
}) {
  const [subject, setSubject] = useState(() => unique(places.map((p) => p.subject))[0] ?? "");
  const [pickedGrade, setGrade] = useState("");
  const [chapter, setChapter] = useState(ANY);
  const [topic, setTopic] = useState(ANY);
  const [difficulty, setDifficulty] = useState<QuizDifficulty | "">("");
  const [size, setSize] = useState(10);

  const inSubject = places.filter((p) => p.subject === subject);
  const grades = unique(inSubject.map((p) => p.grade));
  const grade = grades.includes(pickedGrade) ? pickedGrade : (grades[0] ?? "");
  const inGrade = inSubject.filter((p) => p.grade === grade);
  const inChapter = chapter === ANY ? [] : inGrade.filter((p) => `=${p.chapter}` === chapter);
  const inTopic = (chapter === ANY ? inGrade : inChapter).filter((p) => topic === ANY || `=${p.topic}` === topic);
  const count = inTopic
    .filter((p) => !difficulty || p.difficulty === difficulty)
    .reduce((sum, p) => sum + p.total, 0);

  function submit(event: FormEvent) {
    event.preventDefault();
    void onStart({
      subject,
      grade,
      chapter: chapter === ANY ? undefined : chapter.slice(1),
      topic: topic === ANY ? undefined : topic.slice(1),
      difficulty: difficulty || undefined,
      size,
    });
  }

  function resetPlace() {
    setChapter(ANY);
    setTopic(ANY);
  }

  return (
    <form onSubmit={submit} className={`${cardClass} space-y-4`}>
      <h2 className="text-lg font-semibold text-[#101A5C]">New quiz</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        <Field label="Subject">
          <select
            className={fieldClass}
            value={subject}
            onChange={(e) => {
              setSubject(e.target.value);
              resetPlace();
            }}
          >
            {unique(places.map((p) => p.subject)).map((name) => (
              <option key={name}>{name}</option>
            ))}
          </select>
        </Field>
        <Field label="Class or exam">
          <select
            className={fieldClass}
            value={grade}
            onChange={(e) => {
              setGrade(e.target.value);
              resetPlace();
            }}
          >
            {grades.map((name) => (
              <option key={name} value={name}>
                {name || "General"}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Chapter">
          <select
            className={fieldClass}
            value={chapter}
            onChange={(e) => {
              setChapter(e.target.value);
              setTopic(ANY);
            }}
          >
            <option value={ANY}>All chapters</option>
            {unique(inGrade.map((p) => p.chapter)).map((name) => (
              <option key={name} value={`=${name}`}>
                {name || "Other"}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Topic">
          <select
            className={fieldClass}
            value={topic}
            disabled={chapter === ANY}
            onChange={(e) => setTopic(e.target.value)}
          >
            <option value={ANY}>All topics</option>
            {unique(inChapter.map((p) => p.topic)).map((name) => (
              <option key={name} value={`=${name}`}>
                {name || "Other"}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Difficulty">
          <select
            className={fieldClass}
            value={difficulty}
            onChange={(e) => setDifficulty(e.target.value as QuizDifficulty | "")}
          >
            <option value="">Mixed</option>
            {DIFFICULTIES.map((d) => (
              <option key={d.value} value={d.value}>
                {d.label}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Number of questions">
          <select className={fieldClass} value={size} onChange={(e) => setSize(Number(e.target.value))}>
            {SIZES.map((n) => (
              <option key={n}>{n}</option>
            ))}
          </select>
        </Field>
      </div>
      {count < size ? (
        <p className="text-sm text-slate-600" aria-live="polite">
          {count === 0
            ? "There are no questions for this choice yet."
            : `Only ${count} question${count === 1 ? " is" : "s are"} available for this choice.`}
        </p>
      ) : null}
      <button
        type="submit"
        disabled={busy || count === 0}
        className="w-full rounded-xl bg-[#243B8F] px-4 py-3 text-sm font-semibold text-white transition hover:bg-[#101A5C] disabled:opacity-50"
      >
        {busy ? "Starting…" : "Start quiz"}
      </button>
    </form>
  );
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className="mb-1 block text-sm font-medium text-slate-700">{label}</span>
      {children}
    </label>
  );
}
