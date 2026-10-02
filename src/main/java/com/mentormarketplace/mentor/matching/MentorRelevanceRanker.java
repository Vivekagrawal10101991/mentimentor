package com.mentormarketplace.mentor.matching;

import com.mentormarketplace.mentor.MentorTrack;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hard eligibility + explainable relevance ranking for mentor search.
 *
 * <p>Hard filters (caller responsibility before ranking): learning mode + subject/category.
 * This class ranks eligible mentors and never drops same-category mentors for level/specialization.
 */
public final class MentorRelevanceRanker {

    private MentorRelevanceRanker() {
    }

    public static boolean offersMode(Mentor mentor, String matchMode) {
        if (mentor == null) {
            return false;
        }
        boolean offline = matchMode != null && "offline".equalsIgnoreCase(matchMode.trim());
        String mode = mentor.getTeachingMode() == null ? "" : mentor.getTeachingMode().trim().toUpperCase(Locale.ROOT);
        if (mode.isEmpty()) {
            // Legacy profiles without teachingMode: treat as online-capable (historical default).
            return !offline;
        }
        if ("BOTH".equals(mode)) {
            return true;
        }
        if (offline) {
            return "OFFLINE".equals(mode);
        }
        return "ONLINE".equals(mode);
    }

    public static boolean hasCategory(Mentor mentor, String category) {
        if (mentor == null || category == null || category.isBlank() || mentor.getExpertise() == null) {
            return false;
        }
        String wanted = category.trim();
        return mentor.getExpertise().stream()
                .anyMatch(e -> e != null
                        && e.getCategory() != null
                        && e.getCategory().equalsIgnoreCase(wanted));
    }

    public static MentorRelevance evaluate(
            Mentor mentor,
            String category,
            String requestedSubcategory,
            String academicLevelId
    ) {
        boolean academic = MentorTrack.isAcademicCategory(category);
        Set<AcademicLevel> supported = AcademicLevelSupport.supportedLevels(mentor);
        List<String> specs = AcademicLevelSupport.specializationLabels(mentor, category);

        if (academic) {
            return evaluateAcademic(requestedSubcategory, academicLevelId, supported, specs);
        }
        return evaluateNonAcademic(requestedSubcategory, specs);
    }

    private static MentorRelevance evaluateAcademic(
            String ignoredSubcategory,
            String academicLevelId,
            Set<AcademicLevel> supported,
            List<String> specs
    ) {
        Optional<AcademicLevel> requested = AcademicLevel.fromId(academicLevelId);
        if (requested.isEmpty() || requested.get() == AcademicLevel.OTHER) {
            return new MentorRelevance(
                    MatchType.SUBJECT_MATCH,
                    subjectMatchReason(specs),
                    supported,
                    specs
            );
        }
        AcademicLevel want = requested.get();

        if (supported.contains(want)) {
            return new MentorRelevance(
                    MatchType.EXACT_LEVEL,
                    "Matches your requested level (" + want.label() + ")",
                    supported,
                    specs
            );
        }

        if (!supported.isEmpty() && want.isComparable()) {
            boolean hasHigher = supported.stream()
                    .filter(AcademicLevel::isComparable)
                    .anyMatch(l -> l.rank() > want.rank());
            if (hasHigher) {
                String highest = highestLabel(supported);
                return new MentorRelevance(
                        MatchType.COMPATIBLE_LEVEL,
                        highest == null
                                ? "Teaches higher levels"
                                : "Teaches higher levels · up to " + highest,
                        supported,
                        specs
                );
            }
            String upTo = highestLabel(supported);
            return new MentorRelevance(
                    MatchType.LEVEL_FALLBACK,
                    upTo == null
                            ? "Level may not be an exact match"
                            : "Level may not be an exact match · teaches up to " + upTo,
                    supported,
                    specs
            );
        }

        return new MentorRelevance(
                MatchType.LEVEL_FALLBACK,
                "Level may not be an exact match",
                supported,
                specs
        );
    }

    private static String subjectMatchReason(List<String> specs) {
        if (specs == null || specs.isEmpty()) {
            return "Matches your subject";
        }
        return "Matches your subject · " + String.join(" · ", specs.stream().limit(3).toList());
    }

    private static String highestLabel(Set<AcademicLevel> supported) {
        return supported.stream()
                .filter(AcademicLevel::isComparable)
                .max(Comparator.comparingInt(AcademicLevel::rank))
                .map(AcademicLevel::label)
                .orElse(null);
    }

    private static MentorRelevance evaluateNonAcademic(String requestedSubcategory, List<String> specs) {
        String want = requestedSubcategory == null ? "" : requestedSubcategory.trim();
        if (want.isEmpty()) {
            return new MentorRelevance(
                    MatchType.GENERAL_CATEGORY,
                    specializationDisplay(specs),
                    Set.of(),
                    specs
            );
        }

        if (specs.stream().anyMatch(s -> specializationEquals(s, want))) {
            return new MentorRelevance(
                    MatchType.SPECIALIZATION_MATCH,
                    "Matches your focus · " + want,
                    Set.of(),
                    specs
            );
        }

        if (specs.stream().anyMatch(s -> specializationRelated(s, want))) {
            return new MentorRelevance(
                    MatchType.RELATED_SPECIALIZATION,
                    "Related specialization · " + specializationDisplay(specs),
                    Set.of(),
                    specs
            );
        }

        return new MentorRelevance(
                MatchType.GENERAL_CATEGORY,
                specializationDisplay(specs),
                Set.of(),
                specs
        );
    }

    private static String specializationDisplay(List<String> specs) {
        if (specs == null || specs.isEmpty()) {
            return "Category mentor";
        }
        return String.join(" · ", specs);
    }

    static boolean specializationEquals(String mentorSub, String requested) {
        if (mentorSub == null || requested == null) {
            return false;
        }
        String a = normalizeTokens(mentorSub);
        String b = normalizeTokens(requested);
        return a.equals(b);
    }

    static boolean specializationRelated(String mentorSub, String requested) {
        if (mentorSub == null || requested == null) {
            return false;
        }
        String a = mentorSub.trim().toLowerCase(Locale.ROOT);
        String b = requested.trim().toLowerCase(Locale.ROOT);
        if (a.contains(b) || b.contains(a)) {
            return true;
        }
        Set<String> mentorTokens = tokenSet(a);
        Set<String> wantTokens = tokenSet(b);
        if (mentorTokens.isEmpty() || wantTokens.isEmpty()) {
            return false;
        }
        long overlap = wantTokens.stream().filter(mentorTokens::contains).count();
        return overlap > 0;
    }

    private static String normalizeTokens(String value) {
        return value.trim().toLowerCase(Locale.ROOT)
                .replace('–', '-')
                .replace('—', '-')
                .replaceAll("\\s+", " ");
    }

    private static Set<String> tokenSet(String value) {
        String[] parts = value.split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String p : parts) {
            if (p.length() >= 3) {
                tokens.add(p);
            }
        }
        return Set.copyOf(tokens);
    }

    /**
     * Comparator: match tier ASC, then available DESC, sessions DESC, rating DESC, price ASC.
     */
    public static Comparator<ScoredMentor> comparator() {
        return (a, b) -> {
            int tier = Integer.compare(a.relevance().matchType().tier(), b.relevance().matchType().tier());
            if (tier != 0) {
                return tier;
            }
            int avail = Boolean.compare(b.available(), a.available());
            if (avail != 0) {
                return avail;
            }
            int sessions = Integer.compare(b.totalSessions(), a.totalSessions());
            if (sessions != 0) {
                return sessions;
            }
            java.math.BigDecimal ratingA = a.rating() == null ? java.math.BigDecimal.ZERO : a.rating();
            java.math.BigDecimal ratingB = b.rating() == null ? java.math.BigDecimal.ZERO : b.rating();
            int ratingCmp = ratingB.compareTo(ratingA);
            if (ratingCmp != 0) {
                return ratingCmp;
            }
            java.math.BigDecimal priceA = a.hourlyRate() == null ? java.math.BigDecimal.ZERO : a.hourlyRate();
            java.math.BigDecimal priceB = b.hourlyRate() == null ? java.math.BigDecimal.ZERO : b.hourlyRate();
            return priceA.compareTo(priceB);
        };
    }

    /** Lightweight carrier for sorting before DTO mapping. */
    public record ScoredMentor(
            Mentor mentor,
            MentorRelevance relevance,
            boolean available,
            int totalSessions,
            java.math.BigDecimal rating,
            java.math.BigDecimal hourlyRate
    ) {
    }

    public static List<String> categoryExpertiseSubcategories(Mentor mentor, String category) {
        if (mentor == null || mentor.getExpertise() == null) {
            return List.of();
        }
        return mentor.getExpertise().stream()
                .filter(e -> e != null && e.getCategory() != null
                        && e.getCategory().equalsIgnoreCase(category)
                        && e.getSubcategory() != null)
                .map(MentorExpertise::getSubcategory)
                .collect(Collectors.toList());
    }
}
