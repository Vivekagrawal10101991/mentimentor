import type { VerifyOtpResponse } from "@/types";

const USER_ID_KEY = "mm_user_id";
const ACCESS_TOKEN_KEY = "mm_access_token";
const REFRESH_TOKEN_KEY = "mm_refresh_token";
const ROLES_KEY = "mm_roles";

/** All client session keys (auth + flow prefs). Cleared on logout. */
const SESSION_KEYS = [
  ACCESS_TOKEN_KEY,
  REFRESH_TOKEN_KEY,
  USER_ID_KEY,
  ROLES_KEY,
  "mm_post_auth_return",
  "mm_find_mentor_prefs",
  "mm_find_mentor_rematch_request_id",
] as const;

export function getStoredUserId(): string | null {
  try {
    return sessionStorage.getItem(USER_ID_KEY);
  } catch {
    return null;
  }
}

export function setStoredUserId(userId: string): void {
  try {
    sessionStorage.setItem(USER_ID_KEY, userId);
  } catch {
    /* ignore quota / private mode */
  }
}

export function getStoredAccessToken(): string | null {
  try {
    return sessionStorage.getItem(ACCESS_TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setStoredAccessToken(token: string): void {
  try {
    sessionStorage.setItem(ACCESS_TOKEN_KEY, token);
  } catch {
    /* ignore */
  }
}

export function getStoredRefreshToken(): string | null {
  try {
    return sessionStorage.getItem(REFRESH_TOKEN_KEY);
  } catch {
    return null;
  }
}

/** Saves a sign-in. Admins get no refresh token, so their sessions stay short. */
export function storeSignIn(signIn: VerifyOtpResponse): void {
  setStoredAccessToken(signIn.accessToken);
  setStoredUserId(signIn.user.id);
  setStoredRoles(signIn.user.roles);
  const isAdmin = signIn.user.roles.some((r) =>
    ["admin", "super_admin"].includes(r.toLowerCase())
  );
  try {
    if (signIn.refreshToken && !isAdmin) {
      sessionStorage.setItem(REFRESH_TOKEN_KEY, signIn.refreshToken);
    } else {
      sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    }
  } catch {
    /* ignore */
  }
}

export function isParentSession(): boolean {
  return getStoredRoles().includes("parent");
}

export function clearStoredSession(): void {
  try {
    for (const key of SESSION_KEYS) {
      sessionStorage.removeItem(key);
    }
    // Drop any other mm_* leftovers so logout never keeps prior-user flow state.
    const toRemove: string[] = [];
    for (let i = 0; i < sessionStorage.length; i++) {
      const key = sessionStorage.key(i);
      if (key?.startsWith("mm_")) {
        toRemove.push(key);
      }
    }
    for (const key of toRemove) {
      sessionStorage.removeItem(key);
    }
  } catch {
    /* ignore */
  }
}

export function setStoredRoles(roles: string[]): void {
  try {
    sessionStorage.setItem(ROLES_KEY, JSON.stringify(roles));
  } catch {
    /* ignore */
  }
}

export function getStoredRoles(): string[] {
  try {
    const raw = sessionStorage.getItem(ROLES_KEY);
    if (!raw) {
      return [];
    }
    const parsed = JSON.parse(raw) as unknown;
    return Array.isArray(parsed)
      ? parsed.filter((r): r is string => typeof r === "string")
      : [];
  } catch {
    return [];
  }
}
