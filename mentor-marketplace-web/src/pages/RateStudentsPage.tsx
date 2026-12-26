import { useCallback, useEffect, useState, type FormEvent } from "react";
import { useSearchParams } from "react-router-dom";
import { MobileHeader } from "@/components/ui/mobile-header";
import {
  RATING_POINTS,
  alertClass,
  cardClass,
  cardTitle,
  fieldClass,
  formatDate,
  plainButton,
  primaryButton,
} from "@/components/progress/shared";
import { useRequireAuth } from "@/hooks/useRequireAuth";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type { FeedbackOverview, GivenFeedback, Ratings } from "@/types/progress";

/** Where a mentor rates students after each finished class. */
export function RateStudentsPage() {
  const allowed = useRequireAuth();
  const [params] = useSearchParams();
  const [data, setData] = useState<FeedbackOverview | null>(null);
  const [open, setOpen] = useState<string | null>(params.get("class"));
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const res = await httpClient.get<FeedbackOverview>(endpoints.classFeedback);
      setData(res.data);
    } catch (e) {
      setError(normalizeApiError(e));
    }
  }, []);

  useEffect(() => {
    if (allowed) void load();
  }, [allowed, load]);

  async function saved() {
    setOpen(null);
    await load();
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <MobileHeader title="Rate your students" showBack />
      <main className="mx-auto w-full max-w-2xl space-y-4 px-4 py-5">
        <p className="text-sm text-slate-600">
          Rate each student on five points after a class. The student and their parents see your ratings and comment.
        </p>
        {error ? (
          <p role="alert" className={alertClass}>
            {error}
          </p>
        ) : null}
        {!data && !error ? <p className="text-sm text-slate-500">Loading classes…</p> : null}
        {data ? (
          <>
            <section className={cardClass}>
              <h2 className={cardTitle}>Classes to rate</h2>
              {data.toRate.length === 0 ? (
                <p className="mt-1 text-sm text-slate-600">
                  Nothing to rate now. Classes appear here once they are marked complete.
                </p>
              ) : (
                <ul className="divide-y divide-slate-100">
                  {data.toRate.map((c) => (
                    <li key={c.bookingId} className="py-3">
                      <ClassLine
                        name={c.studentName}
                        time={c.classTime}
                        action={open === c.bookingId ? null : "Rate"}
                        onClick={() => setOpen(c.bookingId)}
                      />
                      {open === c.bookingId ? (
                        <RatingForm bookingId={c.bookingId} onSaved={saved} onCancel={() => setOpen(null)} />
                      ) : null}
                    </li>
                  ))}
                </ul>
              )}
            </section>
            {data.given.length > 0 ? (
              <section className={cardClass}>
                <h2 className={cardTitle}>Your feedback</h2>
                <p className="text-sm text-slate-600">You can change it for 7 days.</p>
                <ul className="divide-y divide-slate-100">
                  {data.given.map((g) => (
                    <li key={g.bookingId} className="py-3">
                      <ClassLine
                        name={g.studentName}
                        time={g.classTime}
                        action={g.editable && open !== g.bookingId ? "Change" : null}
                        onClick={() => setOpen(g.bookingId)}
                      />
                      {open === g.bookingId && g.editable ? (
                        <RatingForm bookingId={g.bookingId} given={g} onSaved={saved} onCancel={() => setOpen(null)} />
                      ) : (
                        <p className="mt-1 text-xs text-slate-600">
                          {RATING_POINTS.map(({ key, label }) => `${label} ${g.ratings[key]}`).join(", ")}
                        </p>
                      )}
                    </li>
                  ))}
                </ul>
              </section>
            ) : null}
          </>
        ) : null}
      </main>
    </div>
  );
}

function ClassLine({
  name,
  time,
  action,
  onClick,
}: {
  name: string;
  time: string;
  action: string | null;
  onClick: () => void;
}) {
  return (
    <div className="flex items-center justify-between gap-3">
      <span className="text-sm">
        <span className="block font-medium text-slate-900">{name}</span>
        <span className="text-slate-600">{formatDate(time)}</span>
      </span>
      {action ? (
        <button type="button" className={plainButton} aria-label={`${action} ${name}`} onClick={onClick}>
          {action}
        </button>
      ) : null}
    </div>
  );
}

function RatingForm({
  bookingId,
  given,
  onSaved,
  onCancel,
}: {
  bookingId: string;
  given?: GivenFeedback;
  onSaved: () => Promise<void>;
  onCancel: () => void;
}) {
  const [ratings, setRatings] = useState<Partial<Ratings>>(given?.ratings ?? {});
  const [comment, setComment] = useState(given?.comment ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const complete = RATING_POINTS.every(({ key }) => ratings[key]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await httpClient.put(endpoints.classFeedbackByBooking(bookingId), { ratings, comment });
      await onSaved();
    } catch (e) {
      setError(normalizeApiError(e));
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className="mt-3 space-y-4">
      <p className="text-xs text-slate-600">1 is the lowest, 5 is the best.</p>
      {RATING_POINTS.map(({ key, label, hint }) => (
        <fieldset key={key}>
          <legend className="text-sm font-medium text-slate-900">
            {label} <span className="font-normal text-slate-500">{hint}</span>
          </legend>
          <div className="mt-2 flex gap-2">
            {[1, 2, 3, 4, 5].map((n) => (
              <label key={n} className="cursor-pointer">
                <input
                  type="radio"
                  name={key}
                  value={n}
                  checked={ratings[key] === n}
                  onChange={() => setRatings((prev) => ({ ...prev, [key]: n }))}
                  className="peer sr-only"
                />
                <span className="flex h-11 w-11 items-center justify-center rounded-xl border border-slate-300 bg-white text-sm font-semibold text-slate-700 peer-checked:border-[#243B8F] peer-checked:bg-[#243B8F] peer-checked:text-white peer-focus-visible:ring-2 peer-focus-visible:ring-[#243B8F]/50">
                  {n}
                </span>
              </label>
            ))}
          </div>
        </fieldset>
      ))}
      <label className="block">
        <span className="mb-1 block text-sm font-medium text-slate-900">Comment (optional)</span>
        <textarea
          className={fieldClass}
          rows={3}
          maxLength={1000}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
        />
      </label>
      {error ? (
        <p role="alert" className={alertClass}>
          {error}
        </p>
      ) : null}
      <div className="flex gap-3">
        <button type="submit" className={primaryButton} disabled={busy || !complete}>
          {busy ? "Saving…" : "Save feedback"}
        </button>
        <button type="button" className={plainButton} disabled={busy} onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
