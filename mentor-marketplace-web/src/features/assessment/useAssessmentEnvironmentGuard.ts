import { useCallback, useEffect, useRef, useState } from "react";

/**
 * Soft anti-cheat policy:
 * - First time the document becomes hidden → warn on return (no terminate) + onVisibilityWarning.
 * - Second leave → terminate with TAB_EXIT.
 * Harmless blur-only events are ignored unless visibility also hides.
 */
export function useAssessmentEnvironmentGuard(options: {
  enabled: boolean;
  onSecondTabExit: () => void;
  onVisibilityWarning?: () => void;
}) {
  const [warning, setWarning] = useState<string | null>(null);
  const leaveCountRef = useRef(0);
  const onSecondRef = useRef(options.onSecondTabExit);
  const onVisibilityWarningRef = useRef(options.onVisibilityWarning);
  onSecondRef.current = options.onSecondTabExit;
  onVisibilityWarningRef.current = options.onVisibilityWarning;

  const dismissWarning = useCallback(() => setWarning(null), []);

  useEffect(() => {
    if (!options.enabled) return;

    const onVisibility = () => {
      if (document.visibilityState === "hidden") {
        leaveCountRef.current += 1;
        if (leaveCountRef.current === 1) {
          onVisibilityWarningRef.current?.();
        }
        if (leaveCountRef.current >= 2) {
          onSecondRef.current();
        }
      } else if (document.visibilityState === "visible" && leaveCountRef.current === 1) {
        setWarning(
          "You left the assessment window. If this happens again, the assessment may be terminated."
        );
      }
    };

    document.addEventListener("visibilitychange", onVisibility);
    return () => document.removeEventListener("visibilitychange", onVisibility);
  }, [options.enabled]);

  return { warning, dismissWarning, resetLeaves: () => { leaveCountRef.current = 0; } };
}
