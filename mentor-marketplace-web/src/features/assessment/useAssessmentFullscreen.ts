import { useCallback, useEffect, useRef, useState } from "react";

function getFullscreenElement(): Element | null {
  const doc = document as Document & {
    webkitFullscreenElement?: Element | null;
  };
  return document.fullscreenElement ?? doc.webkitFullscreenElement ?? null;
}

async function requestFullscreenEl(el: HTMLElement): Promise<void> {
  const anyEl = el as HTMLElement & {
    webkitRequestFullscreen?: () => Promise<void> | void;
  };
  if (el.requestFullscreen) {
    await el.requestFullscreen();
    return;
  }
  if (anyEl.webkitRequestFullscreen) {
    await anyEl.webkitRequestFullscreen();
    return;
  }
  throw new Error("Fullscreen unsupported");
}

export async function exitFullscreenSafe(): Promise<void> {
  const doc = document as Document & {
    webkitExitFullscreen?: () => Promise<void> | void;
  };
  try {
    if (getFullscreenElement()) {
      if (document.exitFullscreen) {
        await document.exitFullscreen();
      } else if (doc.webkitExitFullscreen) {
        await doc.webkitExitFullscreen();
      }
    }
  } catch {
    // Browser may already have exited fullscreen.
  }
}

/**
 * Fullscreen helpers. Browsers can always exit via Escape — we detect that
 * via fullscreenchange rather than claiming we can prevent it.
 */
export function useAssessmentFullscreen(onExitWhileActive: () => void) {
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const activeRef = useRef(false);
  const enteringRef = useRef(false);
  const onExitRef = useRef(onExitWhileActive);
  onExitRef.current = onExitWhileActive;

  const supported =
    typeof document !== "undefined" &&
    !!(
      document.documentElement.requestFullscreen ||
      (document.documentElement as HTMLElement & { webkitRequestFullscreen?: unknown })
        .webkitRequestFullscreen
    );

  useEffect(() => {
    const handleChange = () => {
      const fs = !!getFullscreenElement();
      setIsFullscreen(fs);
      if (!fs && activeRef.current && !enteringRef.current) {
        onExitRef.current();
      }
    };
    document.addEventListener("fullscreenchange", handleChange);
    document.addEventListener("webkitfullscreenchange", handleChange);
    return () => {
      document.removeEventListener("fullscreenchange", handleChange);
      document.removeEventListener("webkitfullscreenchange", handleChange);
    };
  }, []);

  const enter = useCallback(async (el?: HTMLElement | null) => {
    setError(null);
    enteringRef.current = true;
    try {
      await requestFullscreenEl(el ?? document.documentElement);
      setIsFullscreen(true);
      return true;
    } catch {
      setError("Full-screen mode is required to start this assessment.");
      setIsFullscreen(false);
      return false;
    } finally {
      // Allow fullscreenchange to settle before treating exits as violations.
      window.setTimeout(() => {
        enteringRef.current = false;
      }, 400);
    }
  }, []);

  const setActive = useCallback((active: boolean) => {
    activeRef.current = active;
  }, []);

  const exit = useCallback(async () => {
    activeRef.current = false;
    await exitFullscreenSafe();
    setIsFullscreen(false);
  }, []);

  return { isFullscreen, supported, error, setError, enter, exit, setActive };
}
