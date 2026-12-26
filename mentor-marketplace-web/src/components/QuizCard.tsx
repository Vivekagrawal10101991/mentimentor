import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowRight, ListChecks, Lock } from "lucide-react";
import { endpoints, httpClient } from "@/services/api";
import type { QuizAccess } from "@/types/quiz";

/** Entry to quizzes. Locked until the student has paid for a class on Mentimentor. */
export function QuizCard() {
  const navigate = useNavigate();
  const [access, setAccess] = useState<QuizAccess | null>(null);

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<QuizAccess>(endpoints.quizAccess)
      .then((res) => {
        if (!cancelled) setAccess(res.data);
      })
      .catch(() => {
        // The rest of the page works without this card.
      });
    return () => {
      cancelled = true;
    };
  }, []);

  if (!access) return null;

  const locked = !access.unlocked;
  const badge = !access.available ? "Coming soon" : locked ? "Locked" : null;
  return (
    <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
      <h2 className="mb-1 flex items-center gap-2 text-lg font-semibold text-[#101A5C]">
        <ListChecks className="h-5 w-5 text-[#243B8F]" aria-hidden />
        Quizzes
        {badge ? (
          <span className="ml-auto inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-600">
            {access.available ? <Lock className="h-3 w-3" aria-hidden /> : null}
            {badge}
          </span>
        ) : null}
      </h2>
      <p className="text-sm text-slate-600">
        {!access.available
          ? "Practice quizzes by chapter and topic, for students who learn through Mentimentor."
          : locked
            ? "Free with every class you book and pay for on Mentimentor. Practise by chapter and see where you need work."
            : "Included with your classes. Practise by chapter and see which topics need work."}
      </p>
      {access.available ? (
        <button
          type="button"
          onClick={() => navigate(locked ? "/find-mentor" : "/quizzes")}
          className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#101A5C]"
        >
          {locked ? "Book a class to unlock" : "Practise with quizzes"}
          <ArrowRight className="h-4 w-4" aria-hidden />
        </button>
      ) : null}
    </section>
  );
}
