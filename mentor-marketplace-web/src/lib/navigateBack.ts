import type { NavigateFunction } from "react-router-dom";

type NavigateBackOptions = {
  /** Where to go when there is no in-app history to pop. */
  fallback?: string;
  /**
   * React Router location.key — first entry in a session is `"default"`.
   * Pass this when available so we don't bounce to an unrelated browser tab page.
   */
  locationKey?: string;
};

/**
 * Return to the previous in-app page when possible; otherwise use `fallback`.
 */
export function navigateBack(
  navigate: NavigateFunction,
  options: NavigateBackOptions = {}
): void {
  const fallback = options.fallback ?? "/";
  const key = options.locationKey;

  if (key != null) {
    if (key !== "default") {
      navigate(-1);
      return;
    }
    navigate(fallback);
    return;
  }

  if (typeof window !== "undefined" && window.history.length > 1) {
    navigate(-1);
    return;
  }
  navigate(fallback);
}
