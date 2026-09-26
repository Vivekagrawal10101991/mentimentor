import { useCallback, useEffect, useRef, useState } from "react";

/**
 * Local camera preview only — tracks are never recorded or uploaded.
 */
export function useAssessmentCamera() {
  const [stream, setStream] = useState<MediaStream | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [ready, setReady] = useState(false);
  const [requesting, setRequesting] = useState(false);
  const streamRef = useRef<MediaStream | null>(null);

  const stop = useCallback(() => {
    const current = streamRef.current;
    if (current) {
      current.getTracks().forEach((track) => track.stop());
      streamRef.current = null;
    }
    setStream(null);
    setReady(false);
  }, []);

  const request = useCallback(async () => {
    setRequesting(true);
    setError(null);
    try {
      if (!navigator.mediaDevices?.getUserMedia) {
        setError("Camera access is required to take this assessment.");
        setReady(false);
        return false;
      }
      stop();
      const media = await navigator.mediaDevices.getUserMedia({
        video: true,
        audio: false,
      });
      streamRef.current = media;
      setStream(media);
      setReady(true);
      return true;
    } catch {
      setError("Camera access is required to take this assessment.");
      setReady(false);
      return false;
    } finally {
      setRequesting(false);
    }
  }, [stop]);

  useEffect(() => () => stop(), [stop]);

  return { stream, ready, error, requesting, request, stop };
}
