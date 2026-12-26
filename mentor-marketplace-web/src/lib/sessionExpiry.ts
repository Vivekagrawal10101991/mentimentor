import {
  clearStoredSession,
  getStoredAccessToken,
  getStoredRefreshToken,
  getStoredRoles,
  isParentSession,
} from "@/lib/sessionUser";
import { refreshSession } from "@/lib/sessionRefresh";
import { setPostAuthReturn } from "@/lib/postAuthRedirect";

/**
 * Decode JWT `exp` (seconds since epoch) without verifying signature.
 * Signature verification is the API's job; this is only for client UX.
 */
export function getAccessTokenExpirySeconds(token: string): number | null {
  try {
    const payload = token.split(".")[1];
    if (!payload) return null;
    const normalized = payload.replace(/-/g, "+").replace(/_/g, "/");
    const padded = normalized.padEnd(
      normalized.length + ((4 - (normalized.length % 4)) % 4),
      "="
    );
    const json = JSON.parse(atob(padded)) as { exp?: unknown };
    return typeof json.exp === "number" ? json.exp : null;
  } catch {
    return null;
  }
}

/** True when a stored access token is missing, malformed, or past `exp`. */
export function isAccessTokenExpired(token?: string | null): boolean {
  const value = token === undefined ? getStoredAccessToken() : token;
  if (!value) return true;
  const exp = getAccessTokenExpirySeconds(value);
  if (exp == null) return false; // can't parse — let the API decide
  // 15s clock skew buffer
  return Date.now() >= (exp - 15) * 1000;
}

/** Signed in, or able to become so again without asking the person. */
export function hasLiveSession(): boolean {
  return !!getStoredAccessToken() && (!isAccessTokenExpired() || !!getStoredRefreshToken());
}

export function hasPortalAdminRole(roles?: string[]): boolean {
  const list = roles ?? getStoredRoles();
  return list.some((r) => r === "admin" || r === "super_admin");
}

function isAuthRoute(pathname: string): boolean {
  return (
    pathname === "/login" ||
    pathname === "/signup" ||
    pathname === "/admin/login" ||
    pathname === "/parent/login" ||
    pathname.startsWith("/login?") ||
    pathname.startsWith("/signup?")
  );
}

let redirectInFlight = false;

/**
 * Clear the session and send the user to sign-in, preserving the current page.
 * Safe to call from axios interceptors (no React router required).
 * Portal admins return to `/admin/login` so member OTP login is not mixed in.
 */
export function redirectToSignInForExpiredSession(options?: {
  /** Override return path; defaults to current location. */
  returnTo?: string;
}): void {
  if (typeof window === "undefined") return;

  const pathname = window.location.pathname;
  const search = window.location.search;
  const portalSession =
    hasPortalAdminRole() || pathname.startsWith("/admin");

  if (isAuthRoute(pathname)) {
    clearStoredSession();
    return;
  }

  if (redirectInFlight) return;
  redirectInFlight = true;

  // Parenthesize: esbuild rejects mixing ?? and ||.
  const returnTo =
    options?.returnTo ??
    (portalSession
      ? "/admin/overview"
      : (pathname + search).length > 0
        ? pathname + search
        : "/");
  const parentSession = isParentSession() || pathname.startsWith("/parent/") || pathname === "/parent";
  clearStoredSession();
  if (parentSession) {
    window.location.assign("/parent/login");
    return;
  }
  if (portalSession) {
    window.location.assign("/admin/login");
    return;
  }
  setPostAuthReturn(returnTo);
  window.location.assign(`/login?next=${encodeURIComponent(returnTo)}`);
}

/** Renews an expired session, or sends the person to sign-in when that is no longer possible. */
export async function renewOrRedirectIfExpired(): Promise<void> {
  const token = getStoredAccessToken();
  if (!token || !isAccessTokenExpired(token)) return;
  if ((await refreshSession()) === "rejected") {
    redirectToSignInForExpiredSession();
  }
}
