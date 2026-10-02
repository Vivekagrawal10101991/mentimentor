package com.mentormarketplace.mentor.matching;

/**
 * Explainable recommendation tiers. Lower {@link #tier()} = higher priority.
 * Do not expose an opaque numeric "match score" as the primary signal.
 */
public enum MatchType {
    /** Academic: mentor explicitly supports the requested level. */
    EXACT_LEVEL(0),
    /** Non-academic: specialization/subcategory matches the request. */
    SPECIALIZATION_MATCH(0),
    /** Academic: no level preference — same-subject mentor. */
    SUBJECT_MATCH(0),

    /** Academic: mentor teaches a higher / covering level band. */
    COMPATIBLE_LEVEL(1),
    /** Non-academic: closely related specialization within the category. */
    RELATED_SPECIALIZATION(1),

    /** Academic: same subject, level not an exact/compatible match (or unknown). */
    LEVEL_FALLBACK(2),
    /** Non-academic: same category, broader / other specialization. */
    GENERAL_CATEGORY(2);

    private final int tier;

    MatchType(int tier) {
        this.tier = tier;
    }

    /** Sort key: lower sorts first. */
    public int tier() {
        return tier;
    }
}
