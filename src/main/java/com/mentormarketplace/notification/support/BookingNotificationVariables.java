package com.mentormarketplace.notification.support;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class BookingNotificationVariables {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final NotificationProperties props;

    public BookingNotificationVariables(NotificationProperties props) {
        this.props = props;
    }

    public Map<String, String> forBooking(Booking booking) {
        Map<String, String> vars = new LinkedHashMap<>();
        User mentee = booking.getMentee();
        Mentor mentor = booking.getMentor();
        User mentorUser = mentor == null ? null : mentor.getUser();

        vars.put("menteeName", displayName(mentee));
        vars.put("mentorName", displayName(mentorUser));
        vars.put("subject", subjectLabel(booking));
        vars.put("sessionMode", sessionModeLabel(booking));
        vars.put("timezone", "IST");
        vars.put("duration", durationLabel(booking));

        Instant start = booking.getScheduledTime() != null
                ? booking.getScheduledTime()
                : booking.getStartTime();
        if (start != null) {
            ZoneId zone = ZoneId.of("Asia/Kolkata");
            vars.put("sessionDate", DATE_FMT.format(start.atZone(zone)));
            vars.put("sessionTime", TIME_FMT.format(start.atZone(zone)));
        } else {
            vars.put("sessionDate", "To be scheduled");
            vars.put("sessionTime", "");
        }

        UUID bookingId = booking.getId();
        String path = bookingId == null ? "/dashboard" : "/bookings/" + bookingId + "/session";
        vars.put("sessionUrl", props.absoluteUrl(path));
        vars.put("dashboardUrl", props.absoluteUrl("/dashboard"));
        vars.put("refundOrPackageMessage",
                "If this session used a package class, the credit handling follows your package rules.");
        return vars;
    }

    public Map<String, String> forReschedule(Booking booking, Instant oldStart) {
        Map<String, String> vars = forBooking(booking);
        ZoneId zone = ZoneId.of("Asia/Kolkata");
        if (oldStart != null) {
            vars.put("oldDate", DATE_FMT.format(oldStart.atZone(zone)));
            vars.put("oldTime", TIME_FMT.format(oldStart.atZone(zone)));
        } else {
            vars.put("oldDate", "Previous time");
            vars.put("oldTime", "");
        }
        Instant start = booking.getScheduledTime() != null
                ? booking.getScheduledTime()
                : booking.getStartTime();
        if (start != null) {
            vars.put("newDate", DATE_FMT.format(start.atZone(zone)));
            vars.put("newTime", TIME_FMT.format(start.atZone(zone)));
        }
        return vars;
    }

    private static String displayName(User user) {
        if (user == null) {
            return "Member";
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
        return "Member";
    }

    private static String subjectLabel(Booking booking) {
        if (booking.getNotes() != null && !booking.getNotes().isBlank()) {
            return booking.getNotes().trim();
        }
        return "Mentoring session";
    }

    private static String sessionModeLabel(Booking booking) {
        if (booking.getSessionMode() == null) {
            return "Online";
        }
        return switch (booking.getSessionMode()) {
            case VIDEO, VOICE, CHAT -> "Online";
            default -> booking.getSessionMode().name();
        };
    }

    private static String durationLabel(Booking booking) {
        if (booking.getStartTime() != null && booking.getEndTime() != null) {
            long mins = Duration.between(booking.getStartTime(), booking.getEndTime()).toMinutes();
            if (mins > 0) {
                return mins + " minutes";
            }
        }
        return "60 minutes";
    }
}
