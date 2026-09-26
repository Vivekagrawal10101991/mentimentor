/**
 * Unit-testable episode logic for attention warnings (no frame spam).
 * One warning per continuous abnormal episode; reset when attention returns.
 */
export type AttentionEpisodeState = {
  abnormalKind: string | null;
  abnormalSince: number | null;
  warnedForCurrentEpisode: boolean;
};

export type AttentionEpisodeResult = {
  next: AttentionEpisodeState;
  emit: { kind: string; durationMs: number } | null;
};

export function advanceAttentionEpisode(
  prev: AttentionEpisodeState,
  kind: string | null,
  now: number,
  sustainMs: number
): AttentionEpisodeResult {
  if (kind == null) {
    return {
      next: { abnormalKind: null, abnormalSince: null, warnedForCurrentEpisode: false },
      emit: null,
    };
  }
  if (prev.abnormalKind !== kind) {
    return {
      next: {
        abnormalKind: kind,
        abnormalSince: now,
        warnedForCurrentEpisode: false,
      },
      emit: null,
    };
  }
  if (
    prev.abnormalSince != null &&
    !prev.warnedForCurrentEpisode &&
    now - prev.abnormalSince >= sustainMs
  ) {
    return {
      next: { ...prev, warnedForCurrentEpisode: true },
      emit: { kind, durationMs: now - prev.abnormalSince },
    };
  }
  return { next: prev, emit: null };
}
