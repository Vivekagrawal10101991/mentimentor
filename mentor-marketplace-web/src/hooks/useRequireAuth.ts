import { useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { navigateRequiringAuth } from "@/lib/postAuthRedirect";
import { hasPortalAdminRole } from "@/lib/sessionExpiry";
import { getStoredAccessToken, getStoredRoles } from "@/lib/sessionUser";

/**
 * Blocks rendering until the user is signed in. Unsigned visitors are sent to
 * login (with return to the current path, or `fallbackReturn`).
 * Portal admin sessions are sent to `/admin/overview` so member APIs are not called.
 */
export function useRequireAuth(options?: {
  authPath?: "/login" | "/signup";
  fallbackReturn?: string;
}): boolean {
  const navigate = useNavigate();
  const location = useLocation();
  const [allowed, setAllowed] = useState(() => {
    const token = getStoredAccessToken();
    if (!token) return false;
    return !hasPortalAdminRole(getStoredRoles());
  });

  useEffect(() => {
    const token = getStoredAccessToken();
    if (!token) {
      setAllowed(false);
      const returnTo =
        options?.fallbackReturn ?? `${location.pathname}${location.search}`;
      navigateRequiringAuth(navigate, returnTo, {
        authPath: options?.authPath ?? "/login",
        replace: true,
      });
      return;
    }
    if (hasPortalAdminRole(getStoredRoles())) {
      setAllowed(false);
      navigate("/admin/overview", { replace: true });
      return;
    }
    setAllowed(true);
  }, [
    navigate,
    location.pathname,
    location.search,
    options?.authPath,
    options?.fallbackReturn,
  ]);

  return allowed;
}
