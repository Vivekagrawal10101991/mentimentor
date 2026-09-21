/** Helpers for online class join timing (uses server join window when available). */

export function formatSessionWhen(iso: string | null | undefined): string {
  if (!iso) {
    return "Time TBD";
  }
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) {
    return "Time TBD";
  }
  return d.toLocaleString(undefined, {
    weekday: "short",
    month: "short",
    day: "numeric",
    hour: "numeric",
    minute: "2-digit",
  });
}

export function formatSessionClock(iso: string | null | undefined): string {
  if (!iso) {
    return "";
  }
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) {
    return "";
  }
  return d.toLocaleTimeString(undefined, {
    hour: "numeric",
    minute: "2-digit",
  });
}

export function isGoogleMeetUrl(value: string): boolean {
  try {
    const url = new URL(value.trim());
    return (
      url.protocol === "https:" &&
      url.hostname.toLowerCase() === "meet.google.com" &&
      url.pathname.length > 1
    );
  } catch {
    return false;
  }
}

export function joinBlockedMessage(
  reason: string | null | undefined,
  scheduledStartIso: string | null | undefined
): string {
  switch (reason) {
    case "missing_link":
      return "Your class is confirmed. Meet details will appear here once scheduling finishes.";
    case "cancelled":
      return "This class was cancelled.";
    case "too_early":
      return scheduledStartIso
        ? `Your class starts at ${formatSessionClock(scheduledStartIso)}.`
        : "Your class isn't open to join yet.";
    case "too_late":
      return "The join window for this class has ended.";
    case "status":
      return "This class isn't ready to join yet.";
    default:
      return "Join isn't available right now.";
  }
}
