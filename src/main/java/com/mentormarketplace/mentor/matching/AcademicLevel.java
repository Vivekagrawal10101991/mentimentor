package com.mentormarketplace.mentor.matching;

import java.util.Locale;
import java.util.Optional;

/**
 * Canonical academic levels used by find-mentor and recommendation ranking.
 * IDs align with mentor-marketplace-web {@code GRADE_OPTIONS}.
 * Ordering is by {@link #rank()} — never compare display labels as strings.
 */
public enum AcademicLevel {
    CLASS_6_8("class-6-8", "Class 6–8", 1),
    CLASS_9_10("class-9-10", "Class 9–10", 2),
    CLASS_11_12("class-11-12", "Class 11–12", 3),
    UNDERGRADUATE("undergraduate", "Undergraduate", 4),
    GRADUATE("graduate", "Graduate / Professional", 5),
    OTHER("other", "Other / Flexible", 0);

    private final String id;
    private final String label;
    private final int rank;

    AcademicLevel(String id, String label, int rank) {
        this.id = id;
        this.label = label;
        this.rank = rank;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    /**
     * Numeric order for proximity / higher-level checks.
     * {@link #OTHER} has rank 0 (non-comparable preference).
     */
    public int rank() {
        return rank;
    }

    public boolean isComparable() {
        return rank > 0;
    }

    public static Optional<AcademicLevel> fromId(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT)
                .replace('_', '-')
                .replace(' ', '-');
        // Common aliases
        if ("college".equals(normalized) || "ug".equals(normalized)) {
            return Optional.of(UNDERGRADUATE);
        }
        if ("pg".equals(normalized) || "postgraduate".equals(normalized)
                || "graduate-professional".equals(normalized)) {
            return Optional.of(GRADUATE);
        }
        for (AcademicLevel level : values()) {
            if (level.id.equals(normalized)) {
                return Optional.of(level);
            }
            if (level.name().equalsIgnoreCase(raw.trim().replace('-', '_'))) {
                return Optional.of(level);
            }
        }
        // Label-ish inputs: "Class 9–10", "class 11-12"
        String compact = normalized.replace("–", "-").replace("—", "-");
        if (compact.contains("6") && compact.contains("8") && compact.contains("class")) {
            return Optional.of(CLASS_6_8);
        }
        if (compact.contains("9") && compact.contains("10") && compact.contains("class")) {
            return Optional.of(CLASS_9_10);
        }
        if (compact.contains("11") && compact.contains("12") && compact.contains("class")) {
            return Optional.of(CLASS_11_12);
        }
        if (compact.contains("undergrad")) {
            return Optional.of(UNDERGRADUATE);
        }
        if (compact.contains("graduate") || compact.contains("professional")) {
            return Optional.of(GRADUATE);
        }
        if ("other".equals(compact) || compact.contains("flexible")) {
            return Optional.of(OTHER);
        }
        return Optional.empty();
    }
}
