import axios from "axios";
import { apiBaseUrl } from "@/config/env";
import { getStoredRefreshToken, storeSignIn } from "@/lib/sessionUser";
import { endpoints } from "@/services/api/endpoints";
import type { VerifyOtpResponse } from "@/types";

/**
 * - refreshed: a new access token is stored
 * - rejected: the person has to sign in again
 * - unavailable: no answer from the server (offline, restarting), so keep the session and try later
 */
export type RefreshOutcome = "refreshed" | "rejected" | "unavailable";

let inFlight: Promise<RefreshOutcome> | null = null;

/** Renews the access token. Calls made at the same time share one request. */
export function refreshSession(): Promise<RefreshOutcome> {
  inFlight ??= requestNewToken().finally(() => {
    inFlight = null;
  });
  return inFlight;
}

async function requestNewToken(): Promise<RefreshOutcome> {
  const refreshToken = getStoredRefreshToken();
  if (!refreshToken) return "rejected";
  try {
    const { data } = await axios.post<VerifyOtpResponse>(
      `${apiBaseUrl}${endpoints.refreshSession}`,
      { refreshToken },
      { timeout: 15_000 }
    );
    // Signed out, or signed in as someone else, while waiting.
    if (getStoredRefreshToken() !== refreshToken) return "unavailable";
    storeSignIn(data);
    return "refreshed";
  } catch (error) {
    const status = axios.isAxiosError(error) ? error.response?.status : undefined;
    return status === 401 && getStoredRefreshToken() === refreshToken
      ? "rejected"
      : "unavailable";
  }
}
