import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { redirectIfSessionExpired } from "@/lib/sessionExpiry";

/**
 * Watches for an expired access token while the user stays on a page
 * (tab focus / interval), and sends them to sign-in when it expires.
 */
export function SessionExpiryWatcher() {
  const location = useLocation();

  useEffect(() => {
    if (
      location.pathname === "/login" ||
      location.pathname === "/signup" ||
      location.pathname === "/admin/login"
    ) {
      return;
    }

    redirectIfSessionExpired();

    const onFocus = () => {
      redirectIfSessionExpired();
    };
    const onVisibility = () => {
      if (document.visibilityState === "visible") {
        redirectIfSessionExpired();
      }
    };

    window.addEventListener("focus", onFocus);
    document.addEventListener("visibilitychange", onVisibility);
    // Access token TTL is 15m — poll often enough to catch expiry without spam
    const timer = window.setInterval(() => {
      redirectIfSessionExpired();
    }, 30_000);

    return () => {
      window.removeEventListener("focus", onFocus);
      document.removeEventListener("visibilitychange", onVisibility);
      window.clearInterval(timer);
    };
  }, [location.pathname]);

  return null;
}
