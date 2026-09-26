import { FaceLandmarker, FilesetResolver } from "@mediapipe/tasks-vision";
import {
  advanceAttentionEpisode,
  type AttentionEpisodeState,
} from "./attentionEpisode";

/**
 * Local attention monitoring for assessments.
 * Processes camera frames in the browser only — never uploads frames/screenshots/video.
 *
 * Uses MediaPipe Face Landmarker (works without Chrome experimental flags).
 * Falls back to Chromium FaceDetector when MediaPipe fails to load.
 *
 * Warning spam avoidance: a continuous abnormal state must last >= sustainMs, then
 * exactly one warning is emitted; another warning requires returning to normal first.
 */

export type AttentionWarningKind = "FACE_NOT_DETECTED" | "HEAD_TURN" | "ATTENTION_WARNING";

export type AttentionWarningEvent = {
  eventType: AttentionWarningKind;
  timestamp: string;
  durationMs: number;
};

type Options = {
  enabled: boolean;
  stream: MediaStream | null;
  sustainMs?: number;
  sampleIntervalMs?: number;
  onWarning: (event: AttentionWarningEvent) => void;
};

const MEDIAPIPE_VERSION = "0.10.21";
const WASM_CDN = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${MEDIAPIPE_VERSION}/wasm`;
const MODEL_URL =
  "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task";

/** MediaPipe Face Mesh landmark indices */
const NOSE_TIP = 1;
const LEFT_EYE_OUTER = 33;
const RIGHT_EYE_OUTER = 263;

type FaceDetectorLike = {
  detect: (source: HTMLVideoElement | HTMLCanvasElement) => Promise<
    Array<{ boundingBox: { x: number; y: number; width: number; height: number } }>
  >;
};

let landmarkerPromise: Promise<FaceLandmarker | null> | null = null;

function getFaceLandmarker(): Promise<FaceLandmarker | null> {
  if (!landmarkerPromise) {
    landmarkerPromise = (async () => {
      try {
        const vision = await FilesetResolver.forVisionTasks(WASM_CDN);
        try {
          return await FaceLandmarker.createFromOptions(vision, {
            baseOptions: { modelAssetPath: MODEL_URL, delegate: "GPU" },
            runningMode: "VIDEO",
            numFaces: 1,
            outputFaceBlendshapes: true,
            minFaceDetectionConfidence: 0.5,
            minFacePresenceConfidence: 0.5,
            minTrackingConfidence: 0.5,
          });
        } catch {
          return await FaceLandmarker.createFromOptions(vision, {
            baseOptions: { modelAssetPath: MODEL_URL, delegate: "CPU" },
            runningMode: "VIDEO",
            numFaces: 1,
            outputFaceBlendshapes: true,
            minFaceDetectionConfidence: 0.5,
            minFacePresenceConfidence: 0.5,
            minTrackingConfidence: 0.5,
          });
        }
      } catch {
        return null;
      }
    })();
  }
  return landmarkerPromise;
}

function blendshapeScore(
  categories: Array<{ categoryName: string; score: number }> | undefined,
  name: string
): number {
  if (!categories) return 0;
  return categories.find((c) => c.categoryName === name)?.score ?? 0;
}

/** Classify gaze/head pose from landmarks + optional blendshapes. */
export function classifyAttentionFromLandmarks(
  landmarks: Array<{ x: number; y: number }>,
  blendshapeCategories?: Array<{ categoryName: string; score: number }>
): AttentionWarningKind | null {
  if (!landmarks.length) return "FACE_NOT_DETECTED";

  const nose = landmarks[NOSE_TIP];
  const leftEye = landmarks[LEFT_EYE_OUTER];
  const rightEye = landmarks[RIGHT_EYE_OUTER];
  if (!nose || !leftEye || !rightEye) return "FACE_NOT_DETECTED";

  const eyeMidX = (leftEye.x + rightEye.x) / 2;
  const eyeMidY = (leftEye.y + rightEye.y) / 2;
  const iod = Math.hypot(leftEye.x - rightEye.x, leftEye.y - rightEye.y) || 0.05;
  const yaw = (nose.x - eyeMidX) / iod;
  const pitch = (nose.y - eyeMidY) / iod;

  // Strong head turn left/right
  if (Math.abs(yaw) >= 0.55) return "HEAD_TURN";
  // Looking well below the camera (e.g. phone on desk)
  if (pitch >= 1.25) return "ATTENTION_WARNING";

  const down =
    (blendshapeScore(blendshapeCategories, "eyeLookDownLeft") +
      blendshapeScore(blendshapeCategories, "eyeLookDownRight")) /
    2;
  const lookLeft =
    (blendshapeScore(blendshapeCategories, "eyeLookOutLeft") +
      blendshapeScore(blendshapeCategories, "eyeLookInRight")) /
    2;
  const lookRight =
    (blendshapeScore(blendshapeCategories, "eyeLookOutRight") +
      blendshapeScore(blendshapeCategories, "eyeLookInLeft")) /
    2;
  const side = Math.max(lookLeft, lookRight);

  if (down >= 0.55 || side >= 0.5) return "ATTENTION_WARNING";
  if (Math.abs(yaw) >= 0.4 && side >= 0.35) return "HEAD_TURN";

  return null;
}

function classifyFromBoundingBox(
  box: { x: number; y: number; width: number; height: number },
  videoWidth: number,
  videoHeight: number
): AttentionWarningKind | null {
  const centerX = (box.x + box.width / 2) / Math.max(videoWidth, 1);
  const centerY = (box.y + box.height / 2) / Math.max(videoHeight, 1);
  const offsetX = centerX - 0.5;
  if (Math.abs(offsetX) >= 0.22) return "HEAD_TURN";
  // Face low in frame ≈ looking down / leaning away
  if (centerY >= 0.72) return "ATTENTION_WARNING";
  return null;
}

export function attentionWarningMessage(kind: AttentionWarningKind): string {
  switch (kind) {
    case "FACE_NOT_DETECTED":
      return "We can't see your face clearly. Please face the camera and keep it in view.";
    case "HEAD_TURN":
      return "Please look at the screen. Turning away from the test may be flagged.";
    default:
      return "Please keep your eyes on the assessment. Looking away may be flagged.";
  }
}

export function startAssessmentAttentionMonitor(options: Options): () => void {
  const {
    enabled,
    stream,
    sustainMs = 2000,
    sampleIntervalMs = 350,
    onWarning,
  } = options;

  if (!enabled || !stream) {
    return () => undefined;
  }

  const video = document.createElement("video");
  video.muted = true;
  video.playsInline = true;
  video.srcObject = stream;
  void video.play().catch(() => undefined);

  let cancelled = false;
  let episode: AttentionEpisodeState = {
    abnormalKind: null,
    abnormalSince: null,
    warnedForCurrentEpisode: false,
  };
  let timer: number | null = null;
  let landmarker: FaceLandmarker | null = null;
  let faceDetector: FaceDetectorLike | null = null;
  let mode: "mediapipe" | "facedetector" | "none" = "none";

  const FaceDetectorCtor = (
    window as unknown as {
      FaceDetector?: new (opts?: { maxDetectedFaces?: number }) => FaceDetectorLike;
    }
  ).FaceDetector;

  const emitIfNeeded = (kind: AttentionWarningKind | null) => {
    const now = Date.now();
    const advanced = advanceAttentionEpisode(episode, kind, now, sustainMs);
    episode = advanced.next;
    if (advanced.emit) {
      onWarning({
        eventType: advanced.emit.kind as AttentionWarningKind,
        timestamp: new Date().toISOString(),
        durationMs: advanced.emit.durationMs,
      });
    }
  };

  const sample = async () => {
    if (cancelled || video.readyState < 2) return;
    try {
      if (mode === "mediapipe" && landmarker) {
        const result = landmarker.detectForVideo(video, performance.now());
        const landmarks = result.faceLandmarks?.[0];
        if (!landmarks?.length) {
          emitIfNeeded("FACE_NOT_DETECTED");
          return;
        }
        const categories = result.faceBlendshapes?.[0]?.categories;
        emitIfNeeded(classifyAttentionFromLandmarks(landmarks, categories));
        return;
      }

      if (mode === "facedetector" && faceDetector) {
        const faces = await faceDetector.detect(video);
        if (!faces.length) {
          emitIfNeeded("FACE_NOT_DETECTED");
          return;
        }
        emitIfNeeded(
          classifyFromBoundingBox(faces[0].boundingBox, video.videoWidth, video.videoHeight)
        );
      }
    } catch {
      // skip sample
    }
  };

  void (async () => {
    landmarker = await getFaceLandmarker();
    if (cancelled) return;
    if (landmarker) {
      mode = "mediapipe";
    } else if (FaceDetectorCtor) {
      faceDetector = new FaceDetectorCtor({ maxDetectedFaces: 1 });
      mode = "facedetector";
    } else {
      mode = "none";
      return;
    }
    timer = window.setInterval(() => {
      void sample();
    }, sampleIntervalMs);
  })();

  return () => {
    cancelled = true;
    if (timer != null) window.clearInterval(timer);
    video.pause();
    video.srcObject = null;
  };
}
