import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowRight, Bot, Lock } from "lucide-react";
import { endpoints, httpClient } from "@/services/api";
import type { TutorAccess } from "@/types/tutor";

/** Entry to the AI tutor. Locked until the student has paid for a class on Mentimentor. */
export function AiTutorCard() {
  const navigate = useNavigate();
  const [access, setAccess] = useState<TutorAccess | null>(null);

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<TutorAccess>(endpoints.tutorAccess)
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
    <section className="rounded-2xl bg-[#101A5C] p-5 text-white">
      <h2 className="mb-1 flex items-center gap-2 text-lg font-semibold">
        <Bot className="h-5 w-5 text-[#DFFF2F]" aria-hidden />
        AI tutor
        {badge ? (
          <span className="ml-auto inline-flex items-center gap-1 rounded-full bg-white/15 px-2.5 py-1 text-xs font-medium">
            {access.available ? <Lock className="h-3 w-3" aria-hidden /> : null}
            {badge}
          </span>
        ) : null}
      </h2>
      <p className="text-sm text-white/80">
        {!access.available
          ? "Help with doubts between classes, for students who learn through Mentimentor."
          : locked
          ? "Free with every class you book and pay for on Mentimentor. Get help with doubts any time between classes."
          : "Included with your classes. Ask a doubt, get a hint or practise before your next class."}
      </p>
      {access.available ? (
        <button
          type="button"
          onClick={() => navigate(locked ? "/find-mentor" : "/ai-tutor")}
          className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[#DFFF2F] px-4 py-2.5 text-sm font-semibold text-[#101A5C] transition hover:bg-[#cdf01a]"
        >
          {locked ? "Book a class to unlock" : "Open AI tutor"}
          <ArrowRight className="h-4 w-4" aria-hidden />
        </button>
      ) : null}
    </section>
  );
}
