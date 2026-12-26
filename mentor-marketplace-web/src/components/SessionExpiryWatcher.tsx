import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { renewOrRedirectIfExpired } from "@/lib/sessionExpiry";

/**
 * Watches for an expired access token while the user stays on a page
 * (tab focus / interval) and renews it, or sends them to sign-in if it can't be renewed.
 */
export function SessionExpiryWatcher() {
  const location = useLocation();

  useEffect(() => {
    if (
      location.pathname === "/login" ||
      location.pathname === "/signup" ||
      location.pathname === "/parent/login" ||
      location.pathname === "/admin/login"
    ) {
      return;
    }

    void renewOrRedirectIfExpired();

    const onFocus = () => {
      void renewOrRedirectIfExpired();
    };
    const onVisibility = () => {
      if (document.visibilityState === "visible") {
        void renewOrRedirectIfExpired();
      }
    };

    window.addEventListener("focus", onFocus);
    document.addEventListener("visibilitychange", onVisibility);
    // Access tokens are short-lived — poll often enough to catch expiry without spam
    const timer = window.setInterval(() => {
      void renewOrRedirectIfExpired();
    }, 30_000);

    return () => {
      window.removeEventListener("focus", onFocus);
      document.removeEventListener("visibilitychange", onVisibility);
      window.clearInterval(timer);
    };
  }, [location.pathname]);

  return null;
}
