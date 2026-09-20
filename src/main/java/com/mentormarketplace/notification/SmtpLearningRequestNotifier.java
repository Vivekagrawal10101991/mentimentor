package com.mentormarketplace.notification;

import com.mentormarketplace.config.MailNotificationProperties;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.user.model.User;
import jakarta.mail.internet.MimeMessage;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class SmtpLearningRequestNotifier implements LearningRequestNotifier {

    private static final Logger log = LoggerFactory.getLogger(SmtpLearningRequestNotifier.class);

    private final MailNotificationProperties mailProperties;
    private final JavaMailSender mailSender;

    public SmtpLearningRequestNotifier(
            MailNotificationProperties mailProperties,
            JavaMailSender mailSender
    ) {
        this.mailProperties = mailProperties;
        this.mailSender = mailSender;
    }

    @Override
    public void notifyNewLearningRequest(User mentee, LearningRequest request) {
        List<String> recipients = mailProperties.notifyRecipients();
        if (recipients.isEmpty()) {
            log.warn("Skipping learning-request email: no recipients configured");
            return;
        }

        String personName = displayName(mentee);
        String userEmail = blankToDash(mentee.getEmail());
        String subject = "MENTIMENTOR — New learning interest from " + personName;
        String body = buildBody(personName, userEmail, mentee, request);

        if (!mailProperties.isSmtpConfigured()) {
            log.warn(
                    "NOT sending email — SMTP incomplete. enabled={} host='{}' username='{}' "
                            + "from='{}' passwordSet={} recipients={}. Set MAIL_PASSWORD to a Gmail "
                            + "App Password in .env and restart. Subject would have been '{}'.",
                    mailProperties.enabled(),
                    mailProperties.host(),
                    mailProperties.username(),
                    mailProperties.from(),
                    !mailProperties.password().isBlank(),
                    recipients,
                    subject
            );
            log.info("Skipped learning-request email body:\n{}", body);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(mailProperties.from());
            helper.setTo(recipients.toArray(String[]::new));
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(message);
            log.info(
                    "Sent MENTIMENTOR learning-request notification to {} for mentee {}",
                    recipients,
                    mentee.getId()
            );
        } catch (Exception ex) {
            // Never fail the learning request because email delivery failed.
            String hint = "";
            Throwable cause = ex;
            while (cause != null) {
                String msg = cause.getMessage() == null ? "" : cause.getMessage();
                if (msg.contains("Application-specific password")
                        || msg.contains("InvalidSecondFactor")
                        || cause instanceof jakarta.mail.AuthenticationFailedException) {
                    hint = " Gmail requires a 16-character App Password (not your normal "
                            + "login password). Enable 2-Step Verification, then create one at "
                            + "https://myaccount.google.com/apppasswords and set MAIL_PASSWORD "
                            + "to that value (no spaces). Restart the backend after updating .env.";
                    break;
                }
                cause = cause.getCause();
            }
            log.error(
                    "Failed to send MENTIMENTOR learning-request email to {}: {}.{}",
                    recipients,
                    ex.getMessage(),
                    hint,
                    ex
            );
        }
    }

    private static String buildBody(
            String personName,
            String userEmail,
            User mentee,
            LearningRequest request
    ) {
        String phone = phoneDisplay(mentee);
        StringBuilder sb = new StringBuilder();
        sb.append("A mentee on MENTIMENTOR submitted a learning request.\n\n");
        sb.append("Person: ").append(personName).append('\n');
        sb.append("Email: ").append(userEmail).append('\n');
        sb.append("Phone: ").append(phone).append('\n');
        sb.append("User ID: ").append(mentee.getId()).append('\n');
        sb.append('\n');
        sb.append("Interested in learning:\n");
        sb.append("  Category: ").append(blankToDash(request.getCategory())).append('\n');
        sb.append("  Subcategory / subject: ")
                .append(blankToDash(request.getSubcategory()))
                .append('\n');
        sb.append("  Mode: ").append(blankToDash(request.getMode())).append('\n');
        sb.append("  Schedule type: ")
                .append(blankToDash(request.getScheduleType()))
                .append('\n');
        if (notBlank(request.getPreferredSchedule())) {
            sb.append("  Preferred schedule / notes: ")
                    .append(request.getPreferredSchedule().trim())
                    .append('\n');
        }
        if (notBlank(request.getLocationPreference())) {
            sb.append("  Location preference: ")
                    .append(request.getLocationPreference().trim())
                    .append('\n');
        }
        if (notBlank(request.getOfflineVenueType())) {
            sb.append("  Offline venue: ")
                    .append(request.getOfflineVenueType().trim())
                    .append('\n');
        }
        sb.append('\n');
        sb.append("Request ID: ").append(request.getId()).append('\n');
        sb.append("Status: ").append(blankToDash(request.getStatus())).append('\n');
        sb.append('\n');
        sb.append("— Mentimentor notifications\n");
        return sb.toString();
    }

    private static String displayName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
        String last = user.getLastName() == null ? "" : user.getLastName().trim();
        String full = (first + " " + last).trim();
        if (!full.isBlank()) {
            return full;
        }
        if (notBlank(user.getEmail())) {
            return user.getEmail().trim();
        }
        String phone = phoneDisplay(user);
        if (!"—".equals(phone)) {
            return phone;
        }
        return "Unknown mentee";
    }

    private static String phoneDisplay(User user) {
        String cc = user.getCountryCode() == null ? "" : user.getCountryCode().trim();
        String national = user.getPhoneNumber() == null ? "" : user.getPhoneNumber().trim();
        if (cc.isBlank() && national.isBlank()) {
            return "—";
        }
        if ("+999".equals(cc)) {
            return "—";
        }
        if (cc.isBlank()) {
            return national;
        }
        if (!cc.startsWith("+")) {
            cc = "+" + cc;
        }
        return cc + national;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String blankToDash(String value) {
        return notBlank(value) ? value.trim() : "—";
    }
}
