import { FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { AlertTriangle, Calendar, Check, ExternalLink, Video } from "lucide-react";
import { normalizeApiError } from "@/lib/apiError";
import { navigateBack } from "@/lib/navigateBack";
import {
  formatSessionClock,
  formatSessionWhen,
  joinBlockedMessage,
} from "@/lib/sessionJoinWindow";
import { getStoredAccessToken } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type {
  Booking,
  BookingEnvelope,
  CompleteSessionRequest,
  JoinSessionEnvelope,
  SessionReportCategory,
  SessionReportEnvelope,
} from "@/types";

const UUID_RE =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

const REPORT_OPTIONS: { value: SessionReportCategory; label: string }[] = [
  { value: "inappropriate_behaviour", label: "Inappropriate behaviour" },
  { value: "harassment", label: "Harassment" },
  { value: "safety_concern", label: "Safety concern" },
  {
    value: "off_platform_communication",
    label: "Asked to move communication off-platform",
  },
  { value: "technical_issue", label: "Technical issue" },
  { value: "other", label: "Other" },
];

export function OnlineClassSessionPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { bookingId, sessionId } = useParams<{
    bookingId?: string;
    sessionId?: string;
  }>();
  const id = bookingId ?? sessionId;

  const validId = useMemo(() => Boolean(id && UUID_RE.test(id)), [id]);
  const signedIn = Boolean(getStoredAccessToken());

  const [booking, setBooking] = useState<Booking | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const [joining, setJoining] = useState(false);
  const [completing, setCompleting] = useState(false);
  const [syncRetrying, setSyncRetrying] = useState(false);

  const [reportOpen, setReportOpen] = useState(false);
  const [reportCategory, setReportCategory] =
    useState<SessionReportCategory>("technical_issue");
  const [reportDetails, setReportDetails] = useState("");
  const [reportSaving, setReportSaving] = useState(false);
  const [reportDone, setReportDone] = useState(false);

  function goBack() {
    navigateBack(navigate, { fallback: "/dashboard", locationKey: location.key });
  }

  const loadBooking = useCallback(async () => {
    if (!validId || !id) {
      return;
    }
    setLoading(true);
    setErrorMessage(null);
    try {
      const { data } = await httpClient.get<BookingEnvelope>(
        endpoints.bookingById(id)
      );
      setBooking(data.data);
    } catch (err) {
      setBooking(null);
      setErrorMessage(normalizeApiError(err));
    } finally {
      setLoading(false);
    }
  }, [id, validId]);

  useEffect(() => {
    if (!signedIn) {
      setLoading(false);
      return;
    }
    void loadBooking();
  }, [loadBooking, signedIn]);

  useEffect(() => {
    if (!booking?.joinWindow || booking.status === "completed") {
      return;
    }
    const idTimer = window.setInterval(() => {
      void loadBooking();
    }, 30_000);
    return () => window.clearInterval(idTimer);
  }, [booking?.joinWindow, booking?.status, loadBooking]);

  const scheduledIso =
    booking?.scheduledStartTime ??
    booking?.joinWindow?.scheduledStart ??
    booking?.startTime;
  const durationMinutes = booking?.joinWindow?.durationMinutes ?? 60;
  const isMentor = booking?.viewerRole === "mentor";
  const topic =
    booking?.topic?.trim() ||
    (booking?.sessionMode === "video"
      ? "Online class"
      : booking?.sessionMode
        ? `${booking.sessionMode} session`
        : "Session");

  async function handleJoin() {
    if (!id || joining) {
      return;
    }
    setJoining(true);
    setErrorMessage(null);
    try {
      const { data } = await httpClient.post<JoinSessionEnvelope>(
        endpoints.bookingJoin(id)
      );
      if (!data.data.canJoin || !data.data.meetingUrl) {
        setErrorMessage(
          joinBlockedMessage(data.data.joinBlockedReason, scheduledIso)
        );
        await loadBooking();
        return;
      }
      window.open(data.data.meetingUrl, "_blank", "noopener,noreferrer");
      await loadBooking();
    } catch (err) {
      setErrorMessage(normalizeApiError(err));
    } finally {
      setJoining(false);
    }
  }

  async function handleComplete() {
    if (!id || !booking?.viewerRole || completing) {
      return;
    }
    setCompleting(true);
    setErrorMessage(null);
    try {
      const payload: CompleteSessionRequest = {
        actorRole: booking.viewerRole,
      };
      await httpClient.post(endpoints.bookingComplete(id), payload);
      await loadBooking();
    } catch (err) {
      setErrorMessage(normalizeApiError(err));
    } finally {
      setCompleting(false);
    }
  }

  async function handleRetrySync() {
    if (!id || syncRetrying) {
      return;
    }
    setSyncRetrying(true);
    setErrorMessage(null);
    try {
      const { data } = await httpClient.post<BookingEnvelope>(
        endpoints.bookingCalendarSync(id)
      );
      setBooking(data.data);
    } catch (err) {
      setErrorMessage(normalizeApiError(err));
    } finally {
      setSyncRetrying(false);
    }
  }

  async function handleReport(event: FormEvent) {
    event.preventDefault();
    if (!id || reportSaving) {
      return;
    }
    setReportSaving(true);
    setErrorMessage(null);
    try {
      await httpClient.post<SessionReportEnvelope>(endpoints.bookingReport(id), {
        category: reportCategory,
        details: reportDetails.trim() || undefined,
      });
      setReportDone(true);
      setReportOpen(false);
    } catch (err) {
      setErrorMessage(normalizeApiError(err));
    } finally {
      setReportSaving(false);
    }
  }

  if (!signedIn) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16 text-center">
        <p className="text-slate-700">Sign in to open this class.</p>
        <Link to="/login" className="btn-primary mt-4 inline-flex">
          Sign in
        </Link>
      </div>
    );
  }

  if (!validId) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16">
        <p className="alert-error text-sm">Invalid class link.</p>
      </div>
    );
  }

  if (loading && !booking) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16 text-sm text-slate-600">
        Loading class…
      </div>
    );
  }

  if (!booking) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16">
        <p className="alert-error text-sm" role="alert">
          {errorMessage ?? "Class not found."}
        </p>
        <button type="button" onClick={goBack} className="link-back mt-4">
          <span aria-hidden>←</span> Back
        </button>
      </div>
    );
  }

  const canJoin = Boolean(booking.canJoinClass);
  const joinHint = !canJoin
    ? joinBlockedMessage(booking.joinBlockedReason, scheduledIso)
    : null;
  const syncPending =
    booking.calendarSyncStatus === "PENDING" ||
    booking.calendarSyncStatus === "FAILED" ||
    booking.calendarSyncStatus === "REQUIRES_REAUTH";

  return (
    <div className="min-h-screen bg-[linear-gradient(180deg,#f8fafc_0%,#ffffff_42%)]">
      <div className="mx-auto max-w-lg px-4 pb-24 pt-6 sm:px-6">
        <button type="button" onClick={goBack} className="link-back">
          <span aria-hidden>←</span> Back
        </button>

        <header className="mt-6">
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-slate-500">
            {booking.status === "completed"
              ? "Completed class"
              : booking.status === "cancelled"
                ? "Cancelled"
                : isMentor
                  ? "Upcoming session"
                  : "Your upcoming session"}
          </p>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
            {isMentor
              ? `${topic} with ${booking.menteeDisplayName ?? "your learner"}`
              : booking.mentorDisplayName ?? "Your mentor"}
          </h1>
          {!isMentor ? (
            <p className="mt-1 text-base text-slate-600">{topic}</p>
          ) : null}
          <p className="mt-3 text-sm text-slate-600">
            {formatSessionWhen(scheduledIso)}
            <span className="mx-1.5 text-slate-300">·</span>
            {durationMinutes} min
          </p>
        </header>

        {errorMessage ? (
          <p className="alert-error mt-6 text-sm" role="alert">
            {errorMessage}
          </p>
        ) : null}

        <section className="card-surface mt-8 p-5 sm:p-6">
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-500">
            Class
          </h2>

          {isMentor ? (
            <div className="mt-4 space-y-3">
              <p className="flex items-center gap-2 text-sm font-medium text-slate-800">
                <Check
                  className={`h-4 w-4 ${booking.calendarSynced ? "text-emerald-600" : "text-slate-400"}`}
                  aria-hidden
                />
                Google Calendar {booking.calendarSynced ? "✓" : "…"}
              </p>
              <p className="flex items-center gap-2 text-sm font-medium text-slate-800">
                <Check
                  className={`h-4 w-4 ${booking.meetReady ? "text-emerald-600" : "text-slate-400"}`}
                  aria-hidden
                />
                Google Meet {booking.meetReady ? "✓" : "…"}
              </p>
              {syncPending ? (
                <div className="rounded-xl bg-amber-50 px-3 py-2 text-sm text-amber-900">
                  {booking.calendarSyncStatus === "REQUIRES_REAUTH" ? (
                    <>
                      Your Google Calendar connection needs to be renewed.{" "}
                      <Link
                        to="/dashboard?mode=teach&calendar=reconnect"
                        className="font-semibold underline"
                      >
                        Reconnect Google Calendar
                      </Link>
                    </>
                  ) : (
                    <>
                      Scheduling sync is not fully ready yet.
                      {booking.calendarSyncError
                        ? ` ${booking.calendarSyncError}`
                        : ""}
                    </>
                  )}
                  {booking.canRetryCalendarSync ? (
                    <button
                      type="button"
                      className="mt-2 block text-sm font-semibold underline"
                      disabled={syncRetrying}
                      onClick={() => void handleRetrySync()}
                    >
                      {syncRetrying ? "Retrying…" : "Retry sync"}
                    </button>
                  ) : null}
                </div>
              ) : null}
            </div>
          ) : (
            <div className="mt-4 space-y-3">
              {booking.classFullyReady || booking.hasMeetingLink ? (
                <>
                  <p className="text-lg font-semibold text-slate-900">
                    Your class is ready
                  </p>
                  <p className="text-sm text-slate-700">
                    {booking.mentorDisplayName ?? "Your mentor"}
                  </p>
                  <p className="text-sm text-slate-600">{topic}</p>
                  <p className="text-sm text-slate-600">
                    {formatSessionWhen(scheduledIso)}
                  </p>
                </>
              ) : (
                <p className="text-sm text-slate-700">
                  Your class is confirmed. Meet details will appear here once
                  scheduling finishes.
                </p>
              )}
            </div>
          )}

          <div className="mt-6 space-y-3">
            {canJoin ? (
              <button
                type="button"
                onClick={() => void handleJoin()}
                disabled={joining}
                className="btn-primary flex w-full items-center justify-center gap-2 py-3.5 text-base"
              >
                <Video className="h-4 w-4" aria-hidden />
                {joining ? "Opening…" : "Join class"}
                {!joining ? <ExternalLink className="h-4 w-4" aria-hidden /> : null}
              </button>
            ) : (
              <div className="space-y-3">
                {joinHint ? (
                  <p className="text-sm text-slate-600">
                    {booking.joinBlockedReason === "too_early" && scheduledIso
                      ? `Your class starts at ${formatSessionClock(scheduledIso)}.`
                      : joinHint}
                  </p>
                ) : null}
                <button
                  type="button"
                  disabled
                  className="flex w-full cursor-not-allowed items-center justify-center gap-2 rounded-xl bg-slate-200 py-3.5 text-base font-semibold text-slate-500"
                >
                  Join class
                </button>
              </div>
            )}

            {isMentor && booking.canViewGoogleCalendar && booking.googleCalendarHtmlLink ? (
              <a
                href={booking.googleCalendarHtmlLink}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm font-semibold text-slate-800"
              >
                <Calendar className="h-4 w-4" aria-hidden />
                View in Google Calendar
              </a>
            ) : null}
          </div>

          {booking.recordingsNote ? (
            <p className="mt-4 text-xs leading-relaxed text-slate-500">
              {booking.recordingsNote}
            </p>
          ) : null}
        </section>

        <section className="mt-6 space-y-3">
          {booking.canMarkComplete && booking.status !== "completed" ? (
            <button
              type="button"
              onClick={() => void handleComplete()}
              disabled={completing}
              className="w-full rounded-xl border border-slate-300 bg-white px-4 py-3 text-sm font-semibold text-slate-800"
            >
              {completing
                ? "Saving…"
                : isMentor
                  ? "Class completed"
                  : "Confirm class completed"}
            </button>
          ) : null}

          {booking.status === "completed" ? (
            <p className="rounded-xl bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900">
              This class is marked complete.
            </p>
          ) : null}

          {booking.status === "completed" && isMentor ? (
            <button
              type="button"
              onClick={() => navigate(`/rate-students?class=${id}`)}
              className="w-full rounded-xl bg-[#243B8F] px-4 py-3 text-sm font-semibold text-white"
            >
              Rate this student
            </button>
          ) : null}

          {reportDone ? (
            <p className="rounded-xl bg-slate-100 px-4 py-3 text-sm text-slate-700">
              Thanks — your report was received.
            </p>
          ) : null}

          {!reportOpen ? (
            <button
              type="button"
              onClick={() => setReportOpen(true)}
              className="inline-flex items-center gap-2 text-sm font-medium text-slate-600 underline-offset-2 hover:underline"
            >
              <AlertTriangle className="h-4 w-4" aria-hidden />
              Report a problem
            </button>
          ) : (
            <form
              onSubmit={handleReport}
              className="card-surface space-y-3 p-4"
            >
              <h3 className="text-sm font-semibold text-slate-900">
                Report a problem
              </h3>
              <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Category
                <select
                  className="select-modern mt-1.5"
                  value={reportCategory}
                  onChange={(e) =>
                    setReportCategory(e.target.value as SessionReportCategory)
                  }
                >
                  {REPORT_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block text-xs font-semibold uppercase tracking-wider text-slate-500">
                Details (optional)
                <textarea
                  className="input-modern mt-1.5 min-h-[88px] resize-y"
                  maxLength={1000}
                  value={reportDetails}
                  onChange={(e) => setReportDetails(e.target.value)}
                  placeholder="Share what happened. No need to include phone numbers or emails."
                />
              </label>
              <div className="flex flex-wrap gap-2">
                <button
                  type="submit"
                  disabled={reportSaving}
                  className="btn-primary"
                >
                  {reportSaving ? "Sending…" : "Submit report"}
                </button>
                <button
                  type="button"
                  className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-medium"
                  onClick={() => setReportOpen(false)}
                >
                  Cancel
                </button>
              </div>
            </form>
          )}
        </section>
      </div>
    </div>
  );
}
