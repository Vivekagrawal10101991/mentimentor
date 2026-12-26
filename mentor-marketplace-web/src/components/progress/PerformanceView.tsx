import { useEffect, useState, type ReactNode } from "react";
import { normalizeApiError } from "@/lib/apiError";
import { httpClient } from "@/services/api";
import type { Progress, QuizResult } from "@/types/progress";
import { BarRows, ColumnChart, type Column } from "./charts";
import { RATING_POINTS, alertClass, cardClass, cardTitle, formatDate, percent, plural } from "./shared";

const PERIODS = [7, 30, 90];
const SHOWN_TOPICS = 5;
const DAY_MS = 86_400_000;

/** Quiz results, AI tutor use and mentor feedback for one student. Used by students and parents. */
export function PerformanceView({ url, forParent }: { url: string; forParent: boolean }) {
  const [days, setDays] = useState(30);
  const [data, setData] = useState<Progress | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    httpClient
      .get<Progress>(url, { params: { days } })
      .then((res) => {
        if (!cancelled) setData(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [url, days]);

  return (
    <div className="space-y-4">
      <div className="flex gap-2" role="group" aria-label="Period">
        {PERIODS.map((n) => (
          <button
            key={n}
            type="button"
            aria-pressed={days === n}
            onClick={() => setDays(n)}
            className={`rounded-full px-4 py-2 text-sm font-medium transition ${
              days === n ? "bg-[#243B8F] text-white" : "bg-white text-slate-600 hover:text-[#101A5C]"
            }`}
          >
            {n} days
          </button>
        ))}
      </div>
      {error ? (
        <p role="alert" className={alertClass}>
          {error}
        </p>
      ) : null}
      {!data && loading ? <p className="text-sm text-slate-500">Loading results…</p> : null}
      {data && !error ? (
        <div className={`space-y-4 transition-opacity ${loading ? "opacity-50" : ""}`} aria-busy={loading}>
          <Totals data={data} />
          <QuizSection data={data} />
          <TutorSection data={data} forParent={forParent} />
          <FeedbackSection data={data} />
        </div>
      ) : null}
    </div>
  );
}

function Totals({ data }: { data: Progress }) {
  const { quizzes, tutor, feedback } = data;
  const tiles = [
    { label: "Quizzes finished", value: quizzes.count.toLocaleString("en-IN") },
    { label: "Quiz score", value: quizzes.total ? `${percent(quizzes.right, quizzes.total)}%` : "–" },
    { label: "AI tutor questions", value: tutor.questions.toLocaleString("en-IN") },
    { label: "Mentor rating", value: feedback.average ? `${feedback.average.overall.toFixed(1)} of 5` : "–" },
  ];
  return (
    <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
      {tiles.map((tile) => (
        <div key={tile.label} className="flex flex-col-reverse justify-end rounded-2xl border border-[#243B8F]/15 bg-white p-4">
          <dt className="text-xs text-slate-600">{tile.label}</dt>
          <dd className="text-2xl font-semibold text-[#101A5C]">{tile.value}</dd>
        </div>
      ))}
    </dl>
  );
}

function quizName(quiz: QuizResult): string {
  return quiz.topic || quiz.chapter || `${quiz.subject}, all chapters`;
}

function QuizSection({ data }: { data: Progress }) {
  const { recent, topics, count } = data.quizzes;
  if (count === 0) {
    return (
      <Section title="Quiz performance">
        <Empty>No quizzes finished in this period.</Empty>
      </Section>
    );
  }
  const columns: Column[] = [...recent].reverse().map((q) => ({
    key: String(q.id),
    label: `${quizName(q)}, ${shortDay(new Date(q.finishedAt))}`,
    value: percent(q.score, q.total),
    valueText: `${percent(q.score, q.total)}% (${q.score} of ${q.total} right)`,
  }));
  return (
    <Section
      title="Quiz performance"
      note={recent.length === 1 ? "Score in the latest quiz" : `Score in the last ${recent.length} quizzes, oldest first`}
    >
      <ColumnChart
        title="Score in each quiz"
        columns={columns}
        max={100}
        tick={(v) => `${v}%`}
      />
      <Details label="Show quizzes as a list">
        <ul className="divide-y divide-slate-100 text-sm">
          {recent.map((q) => (
            <li key={q.id} className="flex justify-between gap-3 py-2">
              <span>
                {quizName(q)}
                <span className="block text-xs text-slate-500">
                  {[q.subject, q.grade, formatDate(q.finishedAt)].filter(Boolean).join(", ")}
                </span>
              </span>
              <span className="shrink-0 tabular-nums">
                {q.score} of {q.total}
              </span>
            </li>
          ))}
        </ul>
      </Details>
      <h3 className="mb-3 mt-6 text-sm font-semibold text-[#101A5C]">Topics to work on first</h3>
      <BarRows
        rows={topics.slice(0, SHOWN_TOPICS).map((t) => ({
          key: [t.subject, t.grade, t.chapter, t.topic].join("|"),
          label: t.topic || t.chapter,
          note: [t.topic ? t.chapter : "", t.subject, t.grade].filter(Boolean).join(", "),
          share: t.right / t.total,
          valueText: `${t.right} of ${t.total} right`,
        }))}
      />
    </Section>
  );
}

function shortDay(date: Date, utc = false): string {
  return date.toLocaleDateString("en-IN", { day: "numeric", month: "short", timeZone: utc ? "UTC" : undefined });
}

/** One column a day, or one a week for long periods. */
function tutorColumns(data: Progress): Column[] {
  const start = Date.parse(data.from);
  const dayCount = Math.round((Date.parse(data.to) - start) / DAY_MS) + 1;
  const size = dayCount > 31 ? 7 : 1;
  const counts: number[] = new Array(Math.ceil(dayCount / size)).fill(0);
  for (const d of data.tutor.days) {
    counts[Math.floor((Date.parse(d.day) - start) / DAY_MS / size)] += d.questions;
  }
  return counts.map((n, i) => {
    const first = new Date(start + i * size * DAY_MS);
    return {
      key: String(i),
      label: size === 1 ? shortDay(first, true) : `Week of ${shortDay(first, true)}`,
      value: n,
      valueText: plural(n, "question", "questions"),
    };
  });
}

function TutorSection({ data, forParent }: { data: Progress; forParent: boolean }) {
  const { questions, days, recentQuestions } = data.tutor;
  if (questions === 0) {
    return (
      <Section title="AI tutor">
        <Empty>No questions to the AI tutor in this period.</Empty>
      </Section>
    );
  }
  const columns = tutorColumns(data);
  const busiest = Math.max(...columns.map((c) => c.value));
  return (
    <Section
      title="AI tutor"
      note={`${plural(questions, "question", "questions")} on ${plural(days.length, "day", "days")}`}
    >
      <ColumnChart
        title="Questions to the AI tutor"
        columns={columns}
        max={busiest + (busiest % 2)}
        tick={(v) => String(v)}
      />
      <Details label="Show questions per day">
        <ul className="divide-y divide-slate-100 text-sm">
          {days.map((d) => (
            <li key={d.day} className="flex justify-between py-2">
              <span>{shortDay(new Date(d.day), true)}</span>
              <span className="tabular-nums">{plural(d.questions, "question", "questions")}</span>
            </li>
          ))}
        </ul>
      </Details>
      {recentQuestions.length > 0 ? (
        <>
          <h3 className="mb-1 mt-6 text-sm font-semibold text-[#101A5C]">
            {forParent ? "What your child asked" : "What you asked"}
          </h3>
          <ul className="divide-y divide-slate-100 text-sm">
            {recentQuestions.map((q) => (
              <li key={q.askedAt} className="py-2">
                <span className="line-clamp-2 break-words text-slate-900">{q.question}</span>
                <span className="text-xs text-slate-500">{formatDate(q.askedAt)}</span>
              </li>
            ))}
          </ul>
        </>
      ) : null}
    </Section>
  );
}

function FeedbackSection({ data }: { data: Progress }) {
  const { average, classes, count } = data.feedback;
  if (!average) {
    return (
      <Section title="Mentor feedback">
        <Empty>No classes were rated in this period. Mentors can rate a student after each finished class.</Empty>
      </Section>
    );
  }
  return (
    <Section title="Mentor feedback" note={`Average of ${plural(count, "class", "classes")}, out of 5`}>
      <BarRows
        rows={RATING_POINTS.map(({ key, label, hint }) => ({
          key,
          label,
          note: hint,
          share: average[key] / 5,
          valueText: average[key].toFixed(1),
        }))}
      />
      <h3 className="mb-1 mt-6 text-sm font-semibold text-[#101A5C]">Class by class</h3>
      <ul className="divide-y divide-slate-100">
        {classes.map((c, i) => (
          <li key={`${c.classTime}-${i}`} className="py-3 text-sm">
            <p className="font-medium text-slate-900">
              {formatDate(c.classTime)} with {c.mentorName}
            </p>
            {c.comment ? <p className="mt-1 whitespace-pre-line break-words text-slate-700">{c.comment}</p> : null}
            <p className="mt-1 text-xs text-slate-600">
              {RATING_POINTS.map(({ key, label }) => `${label} ${c.ratings[key]}`).join(", ")}
            </p>
          </li>
        ))}
      </ul>
    </Section>
  );
}

function Section({ title, note, children }: { title: string; note?: string; children: ReactNode }) {
  return (
    <section className={cardClass}>
      <h2 className={cardTitle}>{title}</h2>
      {note ? <p className="mb-5 text-sm text-slate-600">{note}</p> : null}
      {children}
    </section>
  );
}

function Empty({ children }: { children: ReactNode }) {
  return <p className="mt-1 text-sm text-slate-600">{children}</p>;
}

function Details({ label, children }: { label: string; children: ReactNode }) {
  return (
    <details className="mt-3">
      <summary className="cursor-pointer text-sm font-medium text-[#243B8F]">{label}</summary>
      <div className="mt-2">{children}</div>
    </details>
  );
}
