package com.mentormarketplace.notification.support;

import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Template variables for {@code LEARNING_REQUEST_CREATED_ADMIN} emails.
 * Only includes fields that exist on the learning-request / mentee models.
 */
@Component
public class LearningRequestAdminEmailVariables {

    private static final DateTimeFormatter CREATED_FMT =
            DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    /** Admin overview is the closest existing UI (no dedicated learning-request admin page). */
    public static final String ADMIN_CTA_PATH = "/admin/overview";

    private final NotificationProperties props;

    public LearningRequestAdminEmailVariables(NotificationProperties props) {
        this.props = props;
    }

    public Map<String, String> forRequest(User mentee, LearningRequest request) {
        Map<String, String> vars = new LinkedHashMap<>();
        putIfPresent(vars, "learnerName", displayName(mentee));
        putIfPresent(vars, "learnerEmail", mentee == null ? null : mentee.getEmail());
        putIfPresent(vars, "learnerPhone", phoneDisplay(mentee));
        putIfPresent(vars, "subject", firstNonBlank(request.getSubcategory(), request.getCategory()));
        putIfPresent(vars, "category", request.getCategory());
        putIfPresent(vars, "academicLevel", request.getCurrentLevel());
        putIfPresent(vars, "sessionMode", modeLabel(request.getMode()));
        putIfPresent(vars, "scheduleType", scheduleTypeLabel(request.getScheduleType()));
        putIfPresent(vars, "preferredSchedule", request.getPreferredSchedule());
        putIfPresent(vars, "locationPreference", request.getLocationPreference());
        putIfPresent(vars, "offlineVenue", offlineVenueLabel(request.getOfflineVenueType()));
        putIfPresent(vars, "requestTrack", requestTrackLabel(request.getRequestTrack()));
        putIfPresent(vars, "goals", request.getGoals());
        putIfPresent(vars, "learnerMessage", request.getOtherDescription());
        putIfPresent(vars, "createdAt", formatCreated(request.getCreatedAt()));
        if (request.getId() != null) {
            vars.put("requestId", request.getId().toString());
        }
        vars.put("adminUrl", props.absoluteUrl(ADMIN_CTA_PATH));
        return vars;
    }

    private static void putIfPresent(Map<String, String> vars, String key, String value) {
        if (value != null && !value.isBlank()) {
            vars.put(key, value.trim());
        }
    }

    private static String formatCreated(Instant createdAt) {
        if (createdAt == null) {
            return null;
        }
        return CREATED_FMT.format(createdAt.atZone(IST)) + " IST";
    }

    private static String displayName(User user) {
        if (user == null) {
            return null;
        }
        String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
        String last = user.getLastName() == null ? "" : user.getLastName().trim();
        String full = (first + " " + last).trim();
        if (!full.isEmpty()) {
            return full;
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail().trim();
        }
        return null;
    }

    private static String phoneDisplay(User user) {
        if (user == null) {
            return null;
        }
        String cc = user.getCountryCode() == null ? "" : user.getCountryCode().trim();
        String national = user.getPhoneNumber() == null ? "" : user.getPhoneNumber().trim();
        if (cc.isBlank() && national.isBlank()) {
            return null;
        }
        if ("+999".equals(cc)) {
            return null;
        }
        if (cc.isBlank()) {
            return national;
        }
        if (!cc.startsWith("+")) {
            cc = "+" + cc;
        }
        return cc + national;
    }

    private static String modeLabel(String mode) {
        if (mode == null || mode.isBlank()) {
            return null;
        }
        String m = mode.trim().toLowerCase(Locale.ROOT);
        if ("online".equals(m)) {
            return "Online";
        }
        if ("offline".equals(m)) {
            return "Offline";
        }
        return mode.trim();
    }

    private static String scheduleTypeLabel(String scheduleType) {
        if (scheduleType == null || scheduleType.isBlank()) {
            return null;
        }
        return switch (scheduleType.trim().toLowerCase(Locale.ROOT)) {
            case "now" -> "As soon as possible";
            case "later" -> "Scheduled later";
            default -> scheduleType.trim();
        };
    }

    private static String offlineVenueLabel(String venue) {
        if (venue == null || venue.isBlank()) {
            return null;
        }
        return switch (venue.trim()) {
            case "AT_MENTOR" -> "At mentor's location";
            case "INVITE_MENTOR" -> "Invite mentor to learner";
            default -> venue.trim();
        };
    }

    private static String requestTrackLabel(String track) {
        if (track == null || track.isBlank()) {
            return null;
        }
        return switch (track.trim().toLowerCase(Locale.ROOT)) {
            case "academic" -> "Academic";
            case "non-academic" -> "Non-academic";
            default -> track.trim();
        };
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }
}
