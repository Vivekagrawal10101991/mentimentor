package com.mentormarketplace.mentor;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Academic vs non-academic mentor track derived from expertise categories
 * (same IDs used by the web onboarding / find-mentor flows).
 */
public final class MentorTrack {

    public static final Set<String> ACADEMIC_CATEGORIES = Set.of(
            "mathematics",
            "physics",
            "chemistry",
            "biology",
            "english",
            "computer-science"
    );

    /**
     * Non-academic catalog IDs plus legacy IDs still present on older profiles.
     * Keep in sync with mentor-marketplace-web nonAcademicCatalog / mentorCategories.
     */
    public static final Set<String> NON_ACADEMIC_CATEGORIES = Set.of(
            "money-investing",
            "makeup-beauty",
            "dance",
            "cooking",
            "baking",
            "fitness",
            "music",
            "photography-video",
            "art",
            "fashion-styling",
            "communication-speaking",
            "languages",
            "sports",
            "diy-crafts",
            "gardening-plants",
            "performance-creative",
            // legacy
            "coding"
    );

    private MentorTrack() {
    }

    public static String normalizeCategory(String category) {
        if (category == null) {
            return "";
        }
        return category.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isAcademicCategory(String category) {
        return ACADEMIC_CATEGORIES.contains(normalizeCategory(category));
    }

    public static boolean isNonAcademicCategory(String category) {
        String cat = normalizeCategory(category);
        return NON_ACADEMIC_CATEGORIES.contains(cat) || !ACADEMIC_CATEGORIES.contains(cat);
    }

    /**
     * Non-academic track when the mentor has at least one skill category and
     * no academic subject categories. Mixed selections follow the academic path.
     */
    public static boolean isNonAcademicOnly(List<MentorExpertise> expertise) {
        if (expertise == null || expertise.isEmpty()) {
            return false;
        }
        boolean hasNonAcademic = false;
        for (MentorExpertise item : expertise) {
            if (item == null || item.getCategory() == null) {
                continue;
            }
            String cat = normalizeCategory(item.getCategory());
            if (isAcademicCategory(cat)) {
                return false;
            }
            if (NON_ACADEMIC_CATEGORIES.contains(cat) || !ACADEMIC_CATEGORIES.contains(cat)) {
                hasNonAcademic = true;
            }
        }
        return hasNonAcademic;
    }

    public static boolean isNonAcademicOnly(Mentor mentor) {
        return mentor != null && isNonAcademicOnly(mentor.getExpertise());
    }

    /**
     * Public marketplace visibility (search, showcase, intro media) after identity
     * verification has been submitted ({@code UNDER_REVIEW} or {@code VERIFIED}).
     *
     * <p>Non-academic mentors must also finish onboarding ({@code COMPLETED}).
     * Academic mentors may defer knowledge/pedagogy assessments and stay
     * {@code IN_PROGRESS} after submit — they are still listed so find-mentor
     * academics shows real mentors instead of placeholders.
     */
    public static boolean isShowcasePubliclyVisible(Mentor mentor) {
        if (mentor == null) {
            return false;
        }
        String onboarding = mentor.getOnboardingStatus() == null ? "" : mentor.getOnboardingStatus();
        String verification = mentor.getVerificationStatus() == null ? "" : mentor.getVerificationStatus();
        boolean reviewed = "UNDER_REVIEW".equalsIgnoreCase(verification)
                || "VERIFIED".equalsIgnoreCase(verification);
        if (!reviewed) {
            return false;
        }
        if ("COMPLETED".equalsIgnoreCase(onboarding)) {
            return true;
        }
        // Academic submit-with-deferred-assessments path.
        return "IN_PROGRESS".equalsIgnoreCase(onboarding) && !isNonAcademicOnly(mentor);
    }
}
