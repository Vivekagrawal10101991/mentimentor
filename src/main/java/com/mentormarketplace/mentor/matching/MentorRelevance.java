package com.mentormarketplace.mentor.matching;

import java.util.List;
import java.util.Set;

/**
 * Explainable relevance result for one mentor in a search candidate pool.
 */
public record MentorRelevance(
        MatchType matchType,
        String matchReason,
        Set<AcademicLevel> supportedLevels,
        List<String> specializations
) {
}
