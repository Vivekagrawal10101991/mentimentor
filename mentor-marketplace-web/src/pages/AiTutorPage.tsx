import { useEffect, useRef, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { Bot, Lock, Send, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { MobileHeader } from "@/components/ui/mobile-header";
import { normalizeApiError } from "@/lib/apiError";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type { TutorAccess, TutorAnswer, TutorTurn } from "@/types/tutor";

const MAX_QUESTION_LENGTH = 2000;
/** The server allows the AI two tries of up to a minute each. */
const ANSWER_TIMEOUT_MS = 130_000;

const STARTERS = [
  "Explain a topic I find hard",
  "Give me 5 practice questions",
  "Help me plan my revision this week",
];

export function AiTutorPage() {
  const navigate = useNavigate();
  const [access, setAccess] = useState<TutorAccess | null>(null);
  const [turns, setTurns] = useState<TutorTurn[]>([]);
  const [draft, setDraft] = useState("");
  const [pending, setPending] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!getStoredAccessToken()) {
      navigate("/login", { replace: true });
      return;
    }
    let cancelled = false;
    Promise.all([
      httpClient.get<TutorAccess>(endpoints.tutorAccess),
      httpClient.get<TutorTurn[]>(endpoints.tutorMessages),
    ])
      .then(([accessRes, turnsRes]) => {
        if (cancelled) return;
        setAccess(accessRes.data);
        setTurns(turnsRes.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, [navigate]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ block: "end" });
  }, [turns, pending]);

  async function ask(event: FormEvent) {
    event.preventDefault();
    const question = draft.trim();
    if (!question || pending) return;
    setPending(question);
    setDraft("");
    setError(null);
    try {
      const res = await httpClient.post<TutorAnswer>(
        endpoints.tutorMessages,
        { question },
        { timeout: ANSWER_TIMEOUT_MS }
      );
      setTurns((prev) => [...prev, res.data.turn]);
      setAccess(
        (prev) => prev && { ...prev, remainingToday: res.data.remainingToday }
      );
    } catch (e) {
      setError(normalizeApiError(e));
      setDraft(question);
    } finally {
      setPending(null);
    }
  }

  async function clearChat() {
    if (!window.confirm("Delete this chat? This can't be undone.")) return;
    try {
      await httpClient.delete(endpoints.tutorMessages);
      setTurns([]);
      setError(null);
    } catch (e) {
      setError(normalizeApiError(e));
    }
  }

  const canAsk = !!access?.unlocked && access.available && access.remainingToday > 0;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <MobileHeader title="AI tutor" showBack />

      <main className="mx-auto w-full max-w-2xl flex-1 space-y-4 px-4 py-5">
        {!access && !error ? (
          <p className="text-sm text-slate-500">Loading your tutor…</p>
        ) : null}

        {access && !access.unlocked ? (
          <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-6 text-center">
            <Lock className="mx-auto mb-3 h-8 w-8 text-[#243B8F]" aria-hidden />
            <h2 className="mb-2 text-lg font-semibold text-[#101A5C]">
              Your AI tutor opens with your classes
            </h2>
            <p className="mb-4 text-sm text-slate-600">
              Book and pay for a class on Mentimentor and the AI tutor is
              included. Paying a mentor outside Mentimentor doesn&apos;t unlock it.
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
            Your AI tutor is included with your classes, but it isn&apos;t
            switched on yet. Please check back soon.
          </p>
        ) : null}

        {canAsk && turns.length === 0 && !pending ? (
          <div className="py-6 text-center">
            <Bot className="mx-auto mb-3 h-10 w-10 text-[#243B8F]" aria-hidden />
            <h2 className="mb-1 text-lg font-semibold text-[#101A5C]">
              What are you studying today?
            </h2>
            <p className="mb-4 text-sm text-slate-600">
              Ask in English, Hindi or any language you like. Parents you have added can see your questions.
            </p>
            <div className="flex flex-wrap justify-center gap-2">
              {STARTERS.map((starter) => (
                <button
                  key={starter}
                  type="button"
                  onClick={() => {
                    setDraft(`${starter}: `);
                    inputRef.current?.focus();
                  }}
                  className="rounded-full border border-[#243B8F]/20 bg-white px-3 py-2 text-sm text-[#243B8F] transition hover:border-[#243B8F]/50"
                >
                  {starter}
                </button>
              ))}
            </div>
          </div>
        ) : null}

        {turns.length > 0 ? (
          <div className="flex justify-end">
            <button
              type="button"
              onClick={clearChat}
              disabled={!!pending}
              className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-800 disabled:opacity-50"
            >
              <Trash2 className="h-3.5 w-3.5" aria-hidden />
              Delete chat
            </button>
          </div>
        ) : null}

        <div className="space-y-4" aria-live="polite">
          {turns.map((turn) => (
            <div key={turn.id} className="space-y-3">
              <QuestionBubble text={turn.question} />
              <p className="mr-6 whitespace-pre-wrap break-words rounded-2xl border border-slate-200 bg-white px-4 py-3 text-sm leading-relaxed text-slate-800">
                {turn.answer}
              </p>
            </div>
          ))}
          {pending ? (
            <div className="space-y-3">
              <QuestionBubble text={pending} />
              <p className="animate-pulse text-sm text-slate-500">
                Working on it…
              </p>
            </div>
          ) : null}
        </div>

        {error ? (
          <p
            role="alert"
            className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900"
          >
            {error}
          </p>
        ) : null}
        <div ref={endRef} className="scroll-mb-44" />
      </main>

      {access?.unlocked && access.available ? (
        <form
          onSubmit={ask}
          className="sticky bottom-0 border-t border-slate-200 bg-white px-4 py-3"
        >
          <div className="mx-auto max-w-2xl">
            <div className="flex items-end gap-2">
              <textarea
                ref={inputRef}
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
                    e.preventDefault();
                    e.currentTarget.form?.requestSubmit();
                  }
                }}
                rows={2}
                maxLength={MAX_QUESTION_LENGTH}
                disabled={!canAsk}
                aria-label="Your question"
                placeholder={
                  canAsk ? "Type your question…" : "No questions left today"
                }
                className="flex-1 resize-none rounded-xl border border-slate-300 px-3 py-2 text-base text-slate-900 outline-none focus:border-[#243B8F] disabled:bg-slate-100"
              />
              <Button
                type="submit"
                size="icon"
                disabled={!canAsk || !!pending || !draft.trim()}
                aria-label="Send question"
                className="bg-[#243B8F] text-white hover:bg-[#101A5C]"
              >
                <Send className="h-5 w-5" aria-hidden />
              </Button>
            </div>
            <p className="mt-2 text-xs text-slate-500">
              {access.remainingToday} of {access.dailyLimit} questions left today.
              This is an AI and can make mistakes: check important answers with
              your mentor. Don&apos;t share personal details.
            </p>
          </div>
        </form>
      ) : null}
    </div>
  );
}

function QuestionBubble({ text }: { text: string }) {
  return (
    <p className="ml-auto w-fit max-w-[85%] whitespace-pre-wrap break-words rounded-2xl bg-[#243B8F] px-4 py-3 text-sm leading-relaxed text-white">
      {text}
    </p>
  );
}
