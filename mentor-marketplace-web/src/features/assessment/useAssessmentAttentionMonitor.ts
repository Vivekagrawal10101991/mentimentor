import { useEffect, useRef } from "react";
import {
  startAssessmentAttentionMonitor,
  type AttentionWarningEvent,
} from "./attentionMonitor";

/**
 * React wrapper: starts/stops local frame analysis when quiz is active.
 * Frames never leave the browser.
 */
export function useAssessmentAttentionMonitor(options: {
  enabled: boolean;
  stream: MediaStream | null;
  onWarning: (event: AttentionWarningEvent) => void;
}) {
  const onWarningRef = useRef(options.onWarning);
  onWarningRef.current = options.onWarning;

  useEffect(() => {
    if (!options.enabled || !options.stream) return;
    return startAssessmentAttentionMonitor({
      enabled: true,
      stream: options.stream,
      onWarning: (e) => onWarningRef.current(e),
    });
  }, [options.enabled, options.stream]);
}
