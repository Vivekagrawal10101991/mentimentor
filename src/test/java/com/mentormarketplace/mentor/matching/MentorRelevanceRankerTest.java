package com.mentormarketplace.mentor.matching;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MentorRelevanceRankerTest {

    @Test
    void onlineExcludesOfflineOnly() {
        Mentor offlineOnly = mentor("OFFLINE", "mathematics", "School Mathematics", null);
        Mentor onlineOnly = mentor("ONLINE", "mathematics", "School Mathematics", null);
        Mentor both = mentor("BOTH", "mathematics", "School Mathematics", null);

        assertFalse(MentorRelevanceRanker.offersMode(offlineOnly, "online"));
        assertTrue(MentorRelevanceRanker.offersMode(onlineOnly, "online"));
        assertTrue(MentorRelevanceRanker.offersMode(both, "online"));
    }

    @Test
    void offlineExcludesOnlineOnly() {
        Mentor offlineOnly = mentor("OFFLINE", "mathematics", "School Mathematics", null);
        Mentor onlineOnly = mentor("ONLINE", "mathematics", "School Mathematics", null);
        Mentor both = mentor("BOTH", "mathematics", "School Mathematics", null);

        assertTrue(MentorRelevanceRanker.offersMode(offlineOnly, "offline"));
        assertFalse(MentorRelevanceRanker.offersMode(onlineOnly, "offline"));
        assertTrue(MentorRelevanceRanker.offersMode(both, "offline"));
    }

    @Test
    void subjectMismatchExcludedByCategoryCheck() {
        Mentor physics = mentor("ONLINE", "physics", "School Physics", "class-9-10");
        assertFalse(MentorRelevanceRanker.hasCategory(physics, "mathematics"));
        assertTrue(MentorRelevanceRanker.hasCategory(physics, "physics"));
    }

    @Test
    void exactLevelRanksAsExact() {
        Mentor m = mentor("ONLINE", "mathematics", "School Mathematics", "class-9-10,class-11-12");
        MentorRelevance r = MentorRelevanceRanker.evaluate(m, "mathematics", null, "class-9-10");
        assertEquals(MatchType.EXACT_LEVEL, r.matchType());
        assertTrue(r.matchReason().toLowerCase().contains("requested level"));
    }

    @Test
    void higherLevelRanksAsCompatible() {
        Mentor m = mentor("ONLINE", "mathematics", "JEE Mathematics", "class-11-12");
        MentorRelevance r = MentorRelevanceRanker.evaluate(m, "mathematics", null, "class-9-10");
        assertEquals(MatchType.COMPATIBLE_LEVEL, r.matchType());
    }

    @Test
    void lowerLevelRemainsFallback() {
        Mentor m = mentor("ONLINE", "mathematics", "Foundation", "class-6-8");
        MentorRelevance r = MentorRelevanceRanker.evaluate(m, "mathematics", null, "class-9-10");
        assertEquals(MatchType.LEVEL_FALLBACK, r.matchType());
        assertTrue(r.matchReason().toLowerCase().contains("not be an exact match")
                || r.matchReason().toLowerCase().contains("up to"));
    }

    @Test
    void unknownLevelsStillProduceFallbackResults() {
        Mentor m = mentor("ONLINE", "mathematics", "School Mathematics", null);
        MentorRelevance r = MentorRelevanceRanker.evaluate(m, "mathematics", null, "class-9-10");
        assertEquals(MatchType.LEVEL_FALLBACK, r.matchType());
    }

    @Test
    void specializationMatchRanksHigherThanGeneral() {
        Mentor baking = mentor("ONLINE", "cooking", "Baking", null);
        Mentor indian = mentor("ONLINE", "cooking", "Indian", null);

        MentorRelevance bakeRel = MentorRelevanceRanker.evaluate(baking, "cooking", "Baking", null);
        MentorRelevance indianRel = MentorRelevanceRanker.evaluate(indian, "cooking", "Baking", null);

        assertEquals(MatchType.SPECIALIZATION_MATCH, bakeRel.matchType());
        assertEquals(MatchType.GENERAL_CATEGORY, indianRel.matchType());
        assertTrue(bakeRel.matchType().tier() < indianRel.matchType().tier());
    }

    @Test
    void relatedSpecializationDoesNotExclude() {
        Mentor desserts = mentor("ONLINE", "cooking", "Baking & Desserts", null);
        MentorRelevance r = MentorRelevanceRanker.evaluate(desserts, "cooking", "Baking", null);
        assertEquals(MatchType.RELATED_SPECIALIZATION, r.matchType());
    }

    @Test
    void unrelatedSpecializationStillGeneralWithinCategory() {
        Mentor french = mentor("ONLINE", "cooking", "French · Gourmet", null);
        MentorRelevance r = MentorRelevanceRanker.evaluate(french, "cooking", "Baking", null);
        assertEquals(MatchType.GENERAL_CATEGORY, r.matchType());
    }

    @Test
    void paginationTierPreserveExactAheadOfFallback() {
        Mentor exact = mentor("ONLINE", "mathematics", "School", "class-9-10");
        exact.setRating(new BigDecimal("3.0"));
        exact.setHourlyRate(new BigDecimal("900"));
        exact.setTotalSessions(1);

        Mentor fallback = mentor("ONLINE", "mathematics", "Foundation", "class-6-8");
        fallback.setRating(new BigDecimal("5.0"));
        fallback.setHourlyRate(new BigDecimal("100"));
        fallback.setTotalSessions(100);

        List<MentorRelevanceRanker.ScoredMentor> scored = new ArrayList<>();
        scored.add(scoredOf(fallback, "mathematics", null, "class-9-10"));
        scored.add(scoredOf(exact, "mathematics", null, "class-9-10"));
        scored.sort(MentorRelevanceRanker.comparator());

        assertEquals(MatchType.EXACT_LEVEL, scored.get(0).relevance().matchType());
        assertEquals(MatchType.LEVEL_FALLBACK, scored.get(1).relevance().matchType());
    }

    @Test
    void academicLevelParserSupportsRange() {
        var levels = AcademicLevelSupport.parseDeclared("class-6-8:class-11-12");
        assertTrue(levels.contains(AcademicLevel.CLASS_6_8));
        assertTrue(levels.contains(AcademicLevel.CLASS_9_10));
        assertTrue(levels.contains(AcademicLevel.CLASS_11_12));
        assertFalse(levels.contains(AcademicLevel.UNDERGRADUATE));
    }

    @Test
    void doesNotAssumeHigherLevelTeachesLower() {
        Mentor m = mentor("ONLINE", "mathematics", "JEE", "class-11-12");
        MentorRelevance r = MentorRelevanceRanker.evaluate(m, "mathematics", null, "class-6-8");
        // Higher than requested → compatible, not exact
        assertEquals(MatchType.COMPATIBLE_LEVEL, r.matchType());
        assertFalse(AcademicLevelSupport.supportedLevels(m).contains(AcademicLevel.CLASS_6_8));
    }

    private static MentorRelevanceRanker.ScoredMentor scoredOf(
            Mentor mentor, String category, String sub, String level
    ) {
        MentorRelevance relevance = MentorRelevanceRanker.evaluate(mentor, category, sub, level);
        return new MentorRelevanceRanker.ScoredMentor(
                mentor,
                relevance,
                false,
                mentor.getTotalSessions(),
                mentor.getRating(),
                mentor.getHourlyRate()
        );
    }

    private static Mentor mentor(String mode, String category, String subcategory, String ageGroups) {
        Mentor m = new Mentor();
        m.setTeachingMode(mode);
        m.setAgeGroupsTaught(ageGroups);
        m.setExpertise(List.of(new MentorExpertise(category, subcategory)));
        m.setRating(new BigDecimal("4.5"));
        m.setHourlyRate(new BigDecimal("500"));
        m.setTotalSessions(10);
        return m;
    }
}
