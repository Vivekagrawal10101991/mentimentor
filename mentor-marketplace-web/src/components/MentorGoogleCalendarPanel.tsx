import { useCallback, useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { Check, Link2Off } from "lucide-react";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type {
  GoogleCalendarConnectUrlEnvelope,
  GoogleCalendarConnection,
  GoogleCalendarConnectionEnvelope,
  WeeklyAvailabilityData,
  WeeklyAvailabilityEnvelope,
} from "@/types";

const DAY_LABELS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

export function MentorGoogleCalendarPanel() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [connection, setConnection] = useState<GoogleCalendarConnection | null>(null);
  const [availability, setAvailability] = useState<WeeklyAvailabilityData | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [flash, setFlash] = useState<string | null>(null);

  const [timezone, setTimezone] = useState(
    Intl.DateTimeFormat().resolvedOptions().timeZone || "Asia/Kolkata"
  );
  const [dayOfWeek, setDayOfWeek] = useState(1);
  const [startTime, setStartTime] = useState("09:00");
  const [endTime, setEndTime] = useState("17:00");
  const [duration, setDuration] = useState(60);
  const [buffer, setBuffer] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [connRes, availRes] = await Promise.all([
        httpClient.get<GoogleCalendarConnectionEnvelope>(
          endpoints.mentorsMeGoogleCalendar
        ),
        httpClient.get<WeeklyAvailabilityEnvelope>(
          endpoints.mentorsMeWeeklyAvailability
        ),
      ]);
      setConnection(connRes.data.data);
      setAvailability(availRes.data.data);
      if (availRes.data.data.timezone) {
        setTimezone(availRes.data.data.timezone);
      }
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    const calendar = searchParams.get("calendar");
    if (!calendar) {
      return;
    }
    if (calendar === "connected") {
      setFlash("Google Calendar connected ✓");
    } else if (calendar === "invalid_state" || calendar === "error") {
      setError("Google Calendar connection failed. Please try again.");
    } else if (calendar === "reconnect") {
      setFlash("Your Google Calendar connection needs to be renewed.");
    }
    const next = new URLSearchParams(searchParams);
    next.delete("calendar");
    setSearchParams(next, { replace: true });
  }, [searchParams, setSearchParams]);

  async function connect() {
    setBusy(true);
    setError(null);
    try {
      const { data } = await httpClient.post<GoogleCalendarConnectUrlEnvelope>(
        endpoints.mentorsMeGoogleCalendarConnect
      );
      window.location.assign(data.data.authorizationUrl);
    } catch (err) {
      setError(normalizeApiError(err));
      setBusy(false);
    }
  }

  async function disconnect() {
    setBusy(true);
    setError(null);
    try {
      const { data } = await httpClient.delete<GoogleCalendarConnectionEnvelope>(
        endpoints.mentorsMeGoogleCalendar
      );
      setConnection(data.data);
      setFlash(null);
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function saveAvailability() {
    setBusy(true);
    setError(null);
    try {
      const existing = availability?.windows ?? [];
      const windows = [
        ...existing.map((w) => ({
          dayOfWeek: w.dayOfWeek,
          startTime: w.startTime.length === 5 ? `${w.startTime}:00` : w.startTime,
          endTime: w.endTime.length === 5 ? `${w.endTime}:00` : w.endTime,
          sessionDurationMinutes: w.sessionDurationMinutes,
          bufferMinutes: w.bufferMinutes,
        })),
        {
          dayOfWeek,
          startTime: startTime.length === 5 ? `${startTime}:00` : startTime,
          endTime: endTime.length === 5 ? `${endTime}:00` : endTime,
          sessionDurationMinutes: duration,
          bufferMinutes: buffer,
        },
      ];
      const { data } = await httpClient.put<WeeklyAvailabilityEnvelope>(
        endpoints.mentorsMeWeeklyAvailability,
        { timezone, windows }
      );
      setAvailability(data.data);
      setFlash("Weekly availability saved");
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function clearAvailability() {
    setBusy(true);
    setError(null);
    try {
      const { data } = await httpClient.put<WeeklyAvailabilityEnvelope>(
        endpoints.mentorsMeWeeklyAvailability,
        { timezone, windows: [] }
      );
      setAvailability(data.data);
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return (
      <div className="rounded-2xl border border-[#243B8F]/15 bg-white p-4 text-sm text-slate-600">
        Loading scheduling…
      </div>
    );
  }

  const connected = Boolean(connection?.connected);
  const requiresReauth = Boolean(connection?.requiresReauth);

  return (
    <div className="space-y-4">
      <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
        <h2 className="text-lg font-semibold text-[#101A5C]">Class scheduling</h2>
        {flash ? (
          <p className="mt-2 text-sm font-medium text-emerald-800">{flash}</p>
        ) : null}
        {error ? (
          <p className="mt-2 text-sm text-rose-700" role="alert">
            {error}
          </p>
        ) : null}

        {connected && !requiresReauth ? (
          <div className="mt-4 space-y-3">
            <p className="flex items-center gap-2 text-sm font-medium text-emerald-800">
              <Check className="h-4 w-4" aria-hidden />
              Google Calendar connected ✓
            </p>
            <p className="text-sm text-slate-600">
              MentiMentor can now handle your class scheduling.
              {connection?.googleEmail ? ` (${connection.googleEmail})` : ""}
            </p>
            <button
              type="button"
              disabled={busy}
              onClick={() => void disconnect()}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
            >
              <Link2Off className="h-4 w-4" aria-hidden />
              Disconnect
            </button>
          </div>
        ) : (
          <div className="mt-4 space-y-3">
            <p className="text-base font-semibold text-slate-900">
              Let us handle the scheduling.
            </p>
            <p className="text-sm text-slate-600">
              {requiresReauth
                ? "Your Google Calendar connection needs to be renewed."
                : "Connect Google Calendar so MentiMentor can find open times, create your class events, and set up Google Meet automatically."}
            </p>
            <button
              type="button"
              disabled={busy}
              onClick={() => void connect()}
              className="rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white"
            >
              {busy
                ? "Opening Google…"
                : requiresReauth
                  ? "Reconnect Google Calendar"
                  : "Connect Google Calendar"}
            </button>
          </div>
        )}
      </section>

      <section className="rounded-2xl border border-[#243B8F]/15 bg-white p-5">
        <h2 className="text-lg font-semibold text-[#101A5C]">
          Weekly availability
        </h2>
        <p className="mt-1 text-sm text-slate-600">
          Bookable recurring hours (separate from &quot;available now&quot; live
          presence).
        </p>

        {availability && availability.windows.length > 0 ? (
          <ul className="mt-3 space-y-1 text-sm text-slate-700">
            {availability.windows.map((w) => (
              <li key={w.id}>
                {DAY_LABELS[w.dayOfWeek - 1] ?? w.dayOfWeek}: {w.startTime.slice(0, 5)}–
                {w.endTime.slice(0, 5)} ({w.sessionDurationMinutes} min
                {w.bufferMinutes ? ` + ${w.bufferMinutes}m buffer` : ""})
              </li>
            ))}
          </ul>
        ) : (
          <p className="mt-3 text-sm text-slate-500">No weekly windows yet.</p>
        )}

        <div className="mt-4 grid grid-cols-2 gap-3">
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Timezone
            <input
              className="input-modern mt-1"
              value={timezone}
              onChange={(e) => setTimezone(e.target.value)}
            />
          </label>
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Day
            <select
              className="select-modern mt-1"
              value={dayOfWeek}
              onChange={(e) => setDayOfWeek(Number(e.target.value))}
            >
              {DAY_LABELS.map((label, idx) => (
                <option key={label} value={idx + 1}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Start
            <input
              type="time"
              className="input-modern mt-1"
              value={startTime}
              onChange={(e) => setStartTime(e.target.value)}
            />
          </label>
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            End
            <input
              type="time"
              className="input-modern mt-1"
              value={endTime}
              onChange={(e) => setEndTime(e.target.value)}
            />
          </label>
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Session (min)
            <input
              type="number"
              min={15}
              max={240}
              className="input-modern mt-1"
              value={duration}
              onChange={(e) => setDuration(Number(e.target.value))}
            />
          </label>
          <label className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Buffer (min)
            <input
              type="number"
              min={0}
              max={120}
              className="input-modern mt-1"
              value={buffer}
              onChange={(e) => setBuffer(Number(e.target.value))}
            />
          </label>
        </div>

        <div className="mt-4 flex flex-wrap gap-2">
          <button
            type="button"
            disabled={busy}
            onClick={() => void saveAvailability()}
            className="rounded-xl bg-[#243B8F] px-4 py-2.5 text-sm font-semibold text-white"
          >
            Add window
          </button>
          {availability && availability.windows.length > 0 ? (
            <button
              type="button"
              disabled={busy}
              onClick={() => void clearAvailability()}
              className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-medium text-slate-700"
            >
              Clear all
            </button>
          ) : null}
        </div>
      </section>
    </div>
  );
}
