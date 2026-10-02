package com.mentormarketplace.notification.email;

import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.notification.NotificationEventType;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Shared branded layout + event-specific content. Dynamic values are HTML-escaped.
 */
@Component
public class BrandedEmailTemplateRenderer implements EmailTemplateRenderer {

    private final NotificationProperties props;

    public BrandedEmailTemplateRenderer(NotificationProperties props) {
        this.props = props;
    }

    @Override
    public RenderedEmail render(NotificationEventType eventType, Map<String, String> variables) {
        Map<String, String> vars = withDefaults(variables);
        EmailCopy copy = copyFor(eventType, vars);
        String subject = apply(copy.subject(), vars, false);
        String heading = copy.heading() == null || copy.heading().isBlank()
                ? subject
                : apply(copy.heading(), vars, false);
        String htmlInner = apply(copy.htmlInner(), vars, true);
        String plainInner = apply(copy.plainInner(), vars, false);
        String ctaLabel = apply(copy.ctaLabel(), vars, false);
        String ctaUrl = apply(copy.ctaUrl(), vars, false);

        String html = wrapHtml(subject, heading, htmlInner, ctaLabel, ctaUrl);
        String plain = wrapPlain(subject, plainInner, ctaLabel, ctaUrl);
        return new RenderedEmail(subject, html, plain);
    }

    private Map<String, String> withDefaults(Map<String, String> variables) {
        Map<String, String> vars = new LinkedHashMap<>();
        if (variables != null) {
            vars.putAll(variables);
        }
        vars.putIfAbsent("supportEmail", props.supportEmail());
        vars.putIfAbsent("supportUrl", props.supportUrl().isBlank()
                ? props.absoluteUrl("/dashboard")
                : props.supportUrl());
        vars.putIfAbsent("privacyUrl", props.privacyUrl().isBlank()
                ? props.absoluteUrl("/privacy")
                : props.privacyUrl());
        vars.putIfAbsent("termsUrl", props.termsUrl().isBlank()
                ? props.absoluteUrl("/terms")
                : props.termsUrl());
        vars.putIfAbsent("dashboardUrl", props.absoluteUrl("/dashboard"));
        vars.putIfAbsent("logoUrl", props.resolvedLogoUrl());
        vars.putIfAbsent("brandName", props.fromName());
        return vars;
    }

    private EmailCopy copyFor(NotificationEventType type, Map<String, String> vars) {
        String sessionUrl = vars.getOrDefault("sessionUrl", props.absoluteUrl("/dashboard"));
        return switch (type) {
            case BOOKING_CONFIRMED -> new EmailCopy(
                    "Your MentiMentor session with {{mentorName}} is confirmed 🎉",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">Your session is all set.</p>
                    <table role="presentation" cellpadding="0" cellspacing="0" style="width:100%;margin:0 0 20px;background:#F8FAFC;border-radius:12px;">
                      <tr><td style="padding:16px 18px;font-size:15px;color:#101A5C;line-height:1.6;">
                        <strong>{{subject}}</strong><br/>
                        {{sessionDate}}<br/>
                        {{sessionTime}} {{timezone}}<br/>
                        {{duration}} · {{sessionMode}}
                      </td></tr>
                    </table>
                    <p style="margin:0 0 8px;font-size:14px;color:#64748B;">With</p>
                    <p style="margin:0 0 20px;font-size:16px;font-weight:700;color:#101A5C;">{{mentorName}}</p>
                    <p style="margin:0;font-size:14px;line-height:1.5;color:#64748B;">You'll be able to join from your MentiMentor session page.</p>
                    """,
                    """
                    Your session is all set.

                    {{subject}}
                    {{sessionDate}}
                    {{sessionTime}} {{timezone}}
                    {{duration}} · {{sessionMode}}

                    With: {{mentorName}}

                    You'll be able to join from your MentiMentor session page.
                    """,
                    "View Session",
                    sessionUrl
            );
            case BOOKING_REQUESTED -> new EmailCopy(
                    "Your MentiMentor session request has been sent",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">Your session request is on its way.</p>
                    <p style="margin:0 0 12px;font-size:15px;color:#101A5C;line-height:1.6;">
                      <strong>{{subject}}</strong><br/>
                      With {{mentorName}}<br/>
                      Requested: {{sessionDate}} · {{sessionTime}} {{timezone}}
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">We'll notify you when it's confirmed.</p>
                    """,
                    """
                    Your session request is on its way.

                    {{subject}}
                    With {{mentorName}}
                    Requested: {{sessionDate}} · {{sessionTime}} {{timezone}}

                    We'll notify you when it's confirmed.
                    """,
                    "View request",
                    sessionUrl
            );
            case BOOKING_RESCHEDULED -> new EmailCopy(
                    "Your MentiMentor session has been rescheduled",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">Your session time has changed.</p>
                    <p style="margin:0 0 8px;font-size:14px;color:#64748B;">Previously</p>
                    <p style="margin:0 0 16px;font-size:15px;color:#101A5C;">{{oldDate}} · {{oldTime}}</p>
                    <p style="margin:0 0 8px;font-size:14px;color:#64748B;">Now</p>
                    <p style="margin:0 0 20px;font-size:15px;font-weight:700;color:#101A5C;">{{newDate}} · {{newTime}} {{timezone}}</p>
                    <p style="margin:0;font-size:14px;color:#64748B;">With {{mentorName}} · {{subject}}</p>
                    """,
                    """
                    Your session time has changed.

                    Previously: {{oldDate}} · {{oldTime}}
                    Now: {{newDate}} · {{newTime}} {{timezone}}

                    With {{mentorName}} · {{subject}}
                    """,
                    "View Updated Session",
                    sessionUrl
            );
            case BOOKING_CANCELLED -> new EmailCopy(
                    "Your MentiMentor session has been cancelled",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your session with {{mentorName}} on {{sessionDate}} at {{sessionTime}} has been cancelled.
                    </p>
                    <p style="margin:0 0 16px;font-size:14px;color:#64748B;">{{refundOrPackageMessage}}</p>
                    """,
                    """
                    Your session with {{mentorName}} on {{sessionDate}} at {{sessionTime}} has been cancelled.

                    {{refundOrPackageMessage}}
                    """,
                    "View Details",
                    sessionUrl
            );
            case PAYMENT_SUCCESSFUL -> new EmailCopy(
                    "Payment received — MentiMentor",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">We've received your payment.</p>
                    <p style="margin:0;font-size:15px;color:#101A5C;line-height:1.6;">
                      Amount: {{amount}}<br/>
                      {{paymentContext}}
                    </p>
                    """,
                    """
                    We've received your payment.

                    Amount: {{amount}}
                    {{paymentContext}}
                    """,
                    "Open Dashboard",
                    props.absoluteUrl("/dashboard")
            );
            case PAYMENT_FAILED -> new EmailCopy(
                    "Payment unsuccessful — MentiMentor",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your payment could not be completed. No charge was finalized.
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">You can try again from your MentiMentor checkout page.</p>
                    """,
                    """
                    Your payment could not be completed. No charge was finalized.
                    You can try again from your MentiMentor checkout page.
                    """,
                    "Open Dashboard",
                    props.absoluteUrl("/dashboard")
            );
            case PACKAGE_PURCHASED -> new EmailCopy(
                    "Your MentiMentor package is ready 🎉",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">Your learning package is ready to use.</p>
                    <p style="margin:0;font-size:15px;color:#101A5C;line-height:1.6;">
                      <strong>{{packageName}}</strong><br/>
                      {{classCount}} classes · {{amount}}<br/>
                      Mentor: {{mentorName}}<br/>
                      Valid until: {{validity}}
                    </p>
                    """,
                    """
                    Your learning package is ready to use.

                    {{packageName}}
                    {{classCount}} classes · {{amount}}
                    Mentor: {{mentorName}}
                    Valid until: {{validity}}
                    """,
                    "View Package",
                    vars.getOrDefault("packageUrl", props.absoluteUrl("/dashboard"))
            );
            case PACKAGE_LOW_BALANCE -> new EmailCopy(
                    "{{remainingClasses}} MentiMentor sessions remaining",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your {{packageName}} package has {{remainingClasses}} class(es) left.
                    </p>
                    """,
                    "Your {{packageName}} package has {{remainingClasses}} class(es) left.",
                    "Book a session",
                    props.absoluteUrl("/dashboard")
            );
            case PACKAGE_EXPIRING -> new EmailCopy(
                    "Your MentiMentor package expires soon",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your {{packageName}} package expires on {{expiryDate}}. Book remaining classes before then.
                    </p>
                    """,
                    "Your {{packageName}} package expires on {{expiryDate}}. Book remaining classes before then.",
                    "Open Dashboard",
                    props.absoluteUrl("/dashboard")
            );
            case MENTOR_APPROVED -> new EmailCopy(
                    "You're officially a MentiMentor mentor 🎉",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Congratulations — your mentor profile has been approved.
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">
                      You can now appear in learner search and start receiving session requests.
                    </p>
                    """,
                    """
                    Congratulations — your mentor profile has been approved.
                    You can now appear in learner search and start receiving session requests.
                    """,
                    "Open mentor dashboard",
                    props.absoluteUrl("/dashboard?mode=teach")
            );
            case MENTOR_INFO_REQUIRED -> new EmailCopy(
                    "Action needed: update your MentiMentor profile",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      We need a bit more information to finish reviewing your mentor profile.
                    </p>
                    <p style="margin:0 0 16px;font-size:15px;color:#101A5C;line-height:1.6;">{{infoRequestNote}}</p>
                    """,
                    """
                    We need a bit more information to finish reviewing your mentor profile.

                    {{infoRequestNote}}
                    """,
                    "Update profile",
                    props.absoluteUrl("/mentor-onboarding")
            );
            case MENTOR_REJECTED -> new EmailCopy(
                    "Update needed for your MentiMentor mentor profile",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      We weren't able to approve your mentor profile at this time.
                    </p>
                    <p style="margin:0 0 16px;font-size:15px;color:#101A5C;line-height:1.6;">{{rejectionReason}}</p>
                    <p style="margin:0;font-size:14px;color:#64748B;">You can update your details and resubmit when ready.</p>
                    """,
                    """
                    We weren't able to approve your mentor profile at this time.

                    {{rejectionReason}}

                    You can update your details and resubmit when ready.
                    """,
                    "Review profile",
                    props.absoluteUrl("/mentor-onboarding")
            );
            case SESSION_REMINDER_24H -> new EmailCopy(
                    "Your MentiMentor session is tomorrow",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Reminder: your session with {{mentorName}} is tomorrow.
                    </p>
                    <p style="margin:0;font-size:15px;color:#101A5C;line-height:1.6;">
                      {{subject}}<br/>
                      {{sessionDate}} · {{sessionTime}} {{timezone}}
                    </p>
                    """,
                    """
                    Reminder: your session with {{mentorName}} is tomorrow.

                    {{subject}}
                    {{sessionDate}} · {{sessionTime}} {{timezone}}
                    """,
                    "View Session",
                    sessionUrl
            );
            case SESSION_REMINDER_10M -> new EmailCopy(
                    "Your MentiMentor session starts in 10 minutes",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your session with {{mentorName}} starts in about 10 minutes.
                    </p>
                    """,
                    "Your session with {{mentorName}} starts in about 10 minutes.",
                    "Join Session",
                    sessionUrl
            );
            case GOOGLE_CALENDAR_REAUTH_REQUIRED -> new EmailCopy(
                    "Reconnect your Google Calendar to manage your MentiMentor sessions",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your Google Calendar connection needs to be renewed so session invites and Meet links keep working.
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">Future scheduling may be affected until you reconnect.</p>
                    """,
                    """
                    Your Google Calendar connection needs to be renewed so session invites and Meet links keep working.
                    Future scheduling may be affected until you reconnect.
                    """,
                    "Reconnect Google Calendar",
                    props.absoluteUrl("/dashboard?mode=teach")
            );
            case GOOGLE_CALENDAR_DISCONNECTED -> new EmailCopy(
                    "Your Google Calendar was disconnected — MentiMentor",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Your Google Calendar is no longer connected to MentiMentor. Reconnect anytime from your mentor dashboard.
                    </p>
                    """,
                    "Your Google Calendar is no longer connected to MentiMentor. Reconnect anytime from your mentor dashboard.",
                    "Open Dashboard",
                    props.absoluteUrl("/dashboard?mode=teach")
            );
            case LEARNING_REQUEST_CREATED -> new EmailCopy(
                    "We received your MentiMentor learning request",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                        Thanks — your learning request for <strong>{{subject}}</strong> ({{sessionMode}}) is in.
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">We'll notify you when mentors respond.</p>
                    """,
                    """
                    Thanks — your learning request for {{subject}} ({{sessionMode}}) is in.
                    We'll notify you when mentors respond.
                    """,
                    "Open Dashboard",
                    props.absoluteUrl("/dashboard?mode=learn")
            );
            case LEARNING_REQUEST_CREATED_ADMIN -> adminLearningRequestCopy(vars);
            case ACCOUNT_CREATED -> new EmailCopy(
                    "Welcome to MentiMentor",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      Welcome{{#greeting}}. Your account is ready — find a mentor or start teaching whenever you like.
                    </p>
                    """.replace("{{#greeting}}", vars.containsKey("menteeName") ? ", {{menteeName}}" : ""),
                    "Welcome to MentiMentor. Your account is ready — find a mentor or start teaching whenever you like.",
                    "Get started",
                    props.absoluteUrl("/dashboard")
            );
            default -> new EmailCopy(
                    "Update from MentiMentor",
                    """
                    <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                      {{headline}}
                    </p>
                    <p style="margin:0;font-size:14px;color:#64748B;">{{body}}</p>
                    """,
                    "{{headline}}\n\n{{body}}",
                    "Open MentiMentor",
                    props.absoluteUrl("/dashboard")
            );
        };
    }

    private EmailCopy adminLearningRequestCopy(Map<String, String> vars) {
        String adminUrl = vars.getOrDefault("adminUrl", props.absoluteUrl("/admin/overview"));
        String detailsHtml = buildAdminLearningRequestDetailsHtml(vars);
        String detailsPlain = buildAdminLearningRequestDetailsPlain(vars);
        String requestIdLine = blank(vars.get("requestId"))
                ? ""
                : """
                  <p style="margin:16px 0 0;font-size:12px;color:#94A3B8;">Request ID: {{requestId}}</p>
                  """;
        String requestIdPlain = blank(vars.get("requestId")) ? "" : "\nRequest ID: {{requestId}}\n";

        return new EmailCopy(
                "New learning request on MentiMentor",
                "A learner is looking for a mentor",
                """
                <p style="margin:0 0 8px;font-size:11px;font-weight:700;letter-spacing:0.08em;text-transform:uppercase;color:#64748B;">
                  New learning request
                </p>
                <p style="margin:0 0 16px;font-size:16px;line-height:1.5;color:#334155;">
                  A new learning request has been submitted on MentiMentor.
                </p>
                <p style="margin:0 0 20px;font-size:14px;line-height:1.5;color:#64748B;">
                  Review the request below and take any required action from the admin dashboard.
                </p>
                %s
                %s
                """.formatted(detailsHtml, requestIdLine),
                """
                A new learning request has been submitted on MentiMentor.

                Review the request below and take any required action from the admin dashboard.

                %s%s
                """.formatted(detailsPlain, requestIdPlain),
                "View Learning Request",
                adminUrl
        );
    }

    private static String buildAdminLearningRequestDetailsHtml(Map<String, String> vars) {
        StringBuilder rows = new StringBuilder();
        appendDetailRowHtml(rows, "Learner", vars.get("learnerName"));
        appendDetailRowHtml(rows, "Email", vars.get("learnerEmail"));
        appendDetailRowHtml(rows, "Phone", vars.get("learnerPhone"));
        appendDetailRowHtml(rows, "Subject / Skill", vars.get("subject"));
        appendDetailRowHtml(rows, "Category", vars.get("category"));
        appendDetailRowHtml(rows, "Track", vars.get("requestTrack"));
        appendDetailRowHtml(rows, "Academic Level", vars.get("academicLevel"));
        appendDetailRowHtml(rows, "Preferred Mode", vars.get("sessionMode"));
        appendDetailRowHtml(rows, "Schedule type", vars.get("scheduleType"));
        appendDetailRowHtml(rows, "Preferred Schedule", vars.get("preferredSchedule"));
        appendDetailRowHtml(rows, "Location", vars.get("locationPreference"));
        appendDetailRowHtml(rows, "Offline venue", vars.get("offlineVenue"));
        appendDetailRowHtml(rows, "Goals", vars.get("goals"));
        appendDetailRowHtml(rows, "Created", vars.get("createdAt"));
        if (!blank(vars.get("learnerMessage"))) {
            rows.append("""
                    <tr>
                      <td colspan="2" style="padding:14px 0 4px;font-size:12px;font-weight:700;letter-spacing:0.04em;text-transform:uppercase;color:#64748B;border-top:1px solid #E2E8F0;">
                        Message
                      </td>
                    </tr>
                    <tr>
                      <td colspan="2" style="padding:4px 0 0;font-size:15px;line-height:1.5;color:#101A5C;">
                        {{learnerMessage}}
                      </td>
                    </tr>
                    """);
        }
        if (rows.isEmpty()) {
            return "";
        }
        return """
                <table role="presentation" cellpadding="0" cellspacing="0" style="width:100%%;margin:0 0 8px;background:#F8FAFC;border-radius:12px;">
                  <tr><td style="padding:16px 18px;">
                    <p style="margin:0 0 12px;font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;color:#64748B;">Learning request</p>
                    <table role="presentation" cellpadding="0" cellspacing="0" style="width:100%%;">
                      %s
                    </table>
                  </td></tr>
                </table>
                """.formatted(rows);
    }

    private static void appendDetailRowHtml(StringBuilder rows, String label, String value) {
        if (blank(value)) {
            return;
        }
        // Value is a template placeholder key already present in vars — emit label only;
        // placeholders are filled later. We pass the raw value key via a mapping:
        // For static labels we embed the escaped-at-apply-time {{key}} by looking up which key
        // matches this value in the caller. Simpler: emit the value as a known placeholder name.
        String placeholder = placeholderForValue(label);
        if (placeholder == null) {
            return;
        }
        rows.append("""
                <tr>
                  <td style="padding:6px 12px 6px 0;vertical-align:top;width:38%%;font-size:13px;color:#64748B;">%s</td>
                  <td style="padding:6px 0;vertical-align:top;font-size:15px;color:#101A5C;font-weight:600;">{{%s}}</td>
                </tr>
                """.formatted(label, placeholder));
    }

    private static String placeholderForValue(String label) {
        return switch (label) {
            case "Learner" -> "learnerName";
            case "Email" -> "learnerEmail";
            case "Phone" -> "learnerPhone";
            case "Subject / Skill" -> "subject";
            case "Category" -> "category";
            case "Track" -> "requestTrack";
            case "Academic Level" -> "academicLevel";
            case "Preferred Mode" -> "sessionMode";
            case "Schedule type" -> "scheduleType";
            case "Preferred Schedule" -> "preferredSchedule";
            case "Location" -> "locationPreference";
            case "Offline venue" -> "offlineVenue";
            case "Goals" -> "goals";
            case "Created" -> "createdAt";
            default -> null;
        };
    }

    private static String buildAdminLearningRequestDetailsPlain(Map<String, String> vars) {
        StringBuilder sb = new StringBuilder();
        appendDetailPlain(sb, "Learner", "learnerName", vars);
        appendDetailPlain(sb, "Email", "learnerEmail", vars);
        appendDetailPlain(sb, "Phone", "learnerPhone", vars);
        appendDetailPlain(sb, "Subject / Skill", "subject", vars);
        appendDetailPlain(sb, "Category", "category", vars);
        appendDetailPlain(sb, "Track", "requestTrack", vars);
        appendDetailPlain(sb, "Academic Level", "academicLevel", vars);
        appendDetailPlain(sb, "Preferred Mode", "sessionMode", vars);
        appendDetailPlain(sb, "Schedule type", "scheduleType", vars);
        appendDetailPlain(sb, "Preferred Schedule", "preferredSchedule", vars);
        appendDetailPlain(sb, "Location", "locationPreference", vars);
        appendDetailPlain(sb, "Offline venue", "offlineVenue", vars);
        appendDetailPlain(sb, "Goals", "goals", vars);
        appendDetailPlain(sb, "Created", "createdAt", vars);
        if (!blank(vars.get("learnerMessage"))) {
            sb.append("\nMessage:\n{{learnerMessage}}\n");
        }
        return sb.toString();
    }

    private static void appendDetailPlain(
            StringBuilder sb,
            String label,
            String key,
            Map<String, String> vars
    ) {
        if (blank(vars.get(key))) {
            return;
        }
        sb.append(label).append(": {{").append(key).append("}}\n");
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private String wrapHtml(String subject, String heading, String inner, String ctaLabel, String ctaUrl) {
        String logo = escape(props.resolvedLogoUrl());
        String brand = escape(props.fromName());
        String support = escape(props.supportEmail().isBlank() ? "support@mentimentor.com" : props.supportEmail());
        String privacy = escape(props.privacyUrl().isBlank() ? props.absoluteUrl("/privacy") : props.privacyUrl());
        String terms = escape(props.termsUrl().isBlank() ? props.absoluteUrl("/terms") : props.termsUrl());
        String cta = (ctaLabel == null || ctaLabel.isBlank() || ctaUrl == null || ctaUrl.isBlank())
                ? ""
                : """
                  <tr><td align="center" style="padding:8px 0 28px;">
                    <a href="%s" style="display:inline-block;background:#101A5C;color:#DFFF2F;text-decoration:none;font-weight:700;font-size:15px;padding:14px 28px;border-radius:999px;">%s</a>
                  </td></tr>
                  """.formatted(escape(ctaUrl), escape(ctaLabel));

        return """
                <!DOCTYPE html>
                <html lang="en"><head><meta charset="utf-8"/><meta name="viewport" content="width=device-width,initial-scale=1"/>
                <title>%s</title></head>
                <body style="margin:0;padding:0;background:#F1F5F9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#F1F5F9;padding:24px 12px;">
                  <tr><td align="center">
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;background:#ffffff;border-radius:16px;overflow:hidden;">
                      <tr><td style="background:#101A5C;padding:20px 24px;">
                        <img src="%s" alt="%s" width="160" height="36" style="display:block;max-width:160px;height:auto;border:0;outline:none;text-decoration:none;color:#FFFFFF;"/>
                      </td></tr>
                      <tr><td style="padding:28px 24px 8px;">
                        <h1 style="margin:0 0 16px;font-size:22px;line-height:1.3;color:#101A5C;">%s</h1>
                        %s
                      </td></tr>
                      %s
                      <tr><td style="padding:0 24px 28px;border-top:1px solid #E2E8F0;">
                        <p style="margin:20px 0 4px;font-size:13px;font-weight:700;color:#101A5C;">%s</p>
                        <p style="margin:0 0 12px;font-size:13px;color:#64748B;">Learn from people who've been there before.</p>
                        <p style="margin:0;font-size:12px;color:#94A3B8;">
                          <a href="mailto:%s" style="color:#243B8F;text-decoration:none;">Support</a>
                          &nbsp;·&nbsp;<a href="%s" style="color:#243B8F;text-decoration:none;">Privacy</a>
                          &nbsp;·&nbsp;<a href="%s" style="color:#243B8F;text-decoration:none;">Terms</a>
                        </p>
                      </td></tr>
                    </table>
                  </td></tr>
                </table>
                </body></html>
                """.formatted(
                escape(subject),
                logo,
                brand,
                escape(heading),
                inner,
                cta,
                brand,
                support,
                privacy,
                terms
        );
    }

    private String wrapPlain(String subject, String inner, String ctaLabel, String ctaUrl) {
        StringBuilder sb = new StringBuilder();
        sb.append(subject).append("\n\n");
        sb.append(inner.trim()).append("\n\n");
        if (ctaLabel != null && !ctaLabel.isBlank() && ctaUrl != null && !ctaUrl.isBlank()) {
            sb.append(ctaLabel).append(": ").append(ctaUrl).append("\n\n");
        }
        sb.append(props.fromName()).append("\n");
        sb.append("Learn from people who've been there before.\n");
        if (!props.supportEmail().isBlank()) {
            sb.append("Support: ").append(props.supportEmail()).append('\n');
        }
        return sb.toString();
    }

    private static String apply(String template, Map<String, String> vars, boolean htmlEscape) {
        if (template == null) {
            return "";
        }
        String out = template;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            String value = e.getValue() == null ? "" : e.getValue();
            String replacement = htmlEscape ? escape(value) : value;
            out = out.replace("{{" + e.getKey() + "}}", replacement);
        }
        // Leave unknown placeholders empty rather than leaking braces awkwardly
        out = out.replaceAll("\\{\\{[a-zA-Z0-9_]+}}", "");
        return out;
    }

    static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        return raw
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private record EmailCopy(
            String subject,
            String heading,
            String htmlInner,
            String plainInner,
            String ctaLabel,
            String ctaUrl
    ) {
        /** Heading defaults to subject (email subject line + visible H1). */
        private EmailCopy(
                String subject,
                String htmlInner,
                String plainInner,
                String ctaLabel,
                String ctaUrl
        ) {
            this(subject, subject, htmlInner, plainInner, ctaLabel, ctaUrl);
        }
    }
}
