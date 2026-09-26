import { useEffect, useMemo, useState } from "react";

/** Displays remaining time from server-authoritative expiresAt (+ optional skew from serverNow). */
export function useServerTimer(expiresAt: string | null | undefined, serverNow?: string | null) {
  const skewMs = useMemo(() => {
    if (!serverNow) return 0;
    const server = Date.parse(serverNow);
    if (Number.isNaN(server)) return 0;
    return server - Date.now();
  }, [serverNow]);

  // Tick so remainingMs is recomputed on an interval — never reuse a stale
  // remaining value from when expiresAt was null (e.g. preflight → quiz).
  const [, setTick] = useState(0);
  useEffect(() => {
    if (!expiresAt) return;
    const id = window.setInterval(() => setTick((t) => t + 1), 250);
    return () => window.clearInterval(id);
  }, [expiresAt]);

  const remainingMs = calcRemaining(expiresAt, skewMs);
  const expired = remainingMs <= 0 && !!expiresAt && Number.isFinite(remainingMs);
  const label = formatMmSs(Math.max(0, Number.isFinite(remainingMs) ? remainingMs : 0));

  return { remainingMs: Number.isFinite(remainingMs) ? remainingMs : 0, expired, label };
}

function calcRemaining(expiresAt: string | null | undefined, skewMs: number): number {
  if (!expiresAt) return Number.POSITIVE_INFINITY;
  const end = Date.parse(expiresAt);
  if (Number.isNaN(end)) return Number.POSITIVE_INFINITY;
  return end - (Date.now() + skewMs);
}

function formatMmSs(ms: number): string {
  const totalSec = Math.ceil(ms / 1000);
  const m = Math.floor(totalSec / 60);
  const s = totalSec % 60;
  return `${m}:${String(s).padStart(2, "0")}`;
}
