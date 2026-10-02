package com.mentormarketplace.mentor.matching;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolves the academic levels a mentor can teach.
 * Prefer explicit {@code ageGroupsTaught}; never invent lower levels from higher ones.
 */
public final class AcademicLevelSupport {

    private AcademicLevelSupport() {
    }

    /**
     * Parses mentor-declared levels from {@code ageGroupsTaught}.
     * Supported formats (comma-separated tokens):
     * <ul>
     *   <li>IDs: {@code class-9-10}, {@code undergraduate}</li>
     *   <li>Range by id: {@code class-6-8:class-11-12} or {@code class-6-8-class-11-12}</li>
     *   <li>Labels: {@code Class 9–10}</li>
     * </ul>
     */
    public static Set<AcademicLevel> supportedLevels(Mentor mentor) {
        if (mentor == null) {
            return Set.of();
        }
        Set<AcademicLevel> fromDeclared = parseDeclared(mentor.getAgeGroupsTaught());
        if (!fromDeclared.isEmpty()) {
            return Collections.unmodifiableSet(fromDeclared);
        }
        // No declared levels — do not guess a teaching range from subject focus labels.
        return Set.of();
    }

    public static Set<AcademicLevel> parseDeclared(String ageGroupsTaught) {
        if (ageGroupsTaught == null || ageGroupsTaught.isBlank()) {
            return Set.of();
        }
        EnumSet<AcademicLevel> levels = EnumSet.noneOf(AcademicLevel.class);
        String[] parts = ageGroupsTaught.split("[,;|/]+");
        for (String part : parts) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            // Explicit from:to range
            if (token.contains(":")) {
                String[] ends = token.split(":", 2);
                addRange(levels, ends[0].trim(), ends[1].trim());
                continue;
            }
            // class-6-8-class-11-12 style
            int secondClass = token.toLowerCase(Locale.ROOT).indexOf("class-", 1);
            if (token.toLowerCase(Locale.ROOT).startsWith("class-") && secondClass > 0) {
                addRange(levels, token.substring(0, secondClass).replaceAll("-+$", ""),
                        token.substring(secondClass));
                continue;
            }
            AcademicLevel.fromId(token).ifPresent(levels::add);
        }
        return levels;
    }

    private static void addRange(EnumSet<AcademicLevel> levels, String fromRaw, String toRaw) {
        AcademicLevel from = AcademicLevel.fromId(fromRaw).orElse(null);
        AcademicLevel to = AcademicLevel.fromId(toRaw).orElse(null);
        if (from == null || to == null || !from.isComparable() || !to.isComparable()) {
            if (from != null) {
                levels.add(from);
            }
            if (to != null) {
                levels.add(to);
            }
            return;
        }
        int lo = Math.min(from.rank(), to.rank());
        int hi = Math.max(from.rank(), to.rank());
        for (AcademicLevel level : AcademicLevel.values()) {
            if (level.isComparable() && level.rank() >= lo && level.rank() <= hi) {
                levels.add(level);
            }
        }
    }

    public static List<String> toIds(Set<AcademicLevel> levels) {
        if (levels == null || levels.isEmpty()) {
            return List.of();
        }
        return levels.stream()
                .sorted((a, b) -> Integer.compare(a.rank() == 0 ? 99 : a.rank(), b.rank() == 0 ? 99 : b.rank()))
                .map(AcademicLevel::id)
                .collect(Collectors.toList());
    }

    public static List<String> specializationLabels(Mentor mentor, String category) {
        if (mentor == null || mentor.getExpertise() == null) {
            return List.of();
        }
        String cat = category == null ? "" : category.trim();
        return mentor.getExpertise().stream()
                .filter(e -> e != null && e.getSubcategory() != null && !e.getSubcategory().isBlank())
                .filter(e -> cat.isEmpty()
                        || (e.getCategory() != null && e.getCategory().equalsIgnoreCase(cat)))
                .map(MentorExpertise::getSubcategory)
                .map(String::trim)
                .distinct()
                .toList();
    }
}
