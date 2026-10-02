package com.mentormarketplace.notification.service;

import com.mentormarketplace.config.MailNotificationProperties;
import com.mentormarketplace.config.NotificationProperties;
import com.mentormarketplace.notification.NotificationChannel;
import com.mentormarketplace.notification.NotificationChannelPolicy;
import com.mentormarketplace.notification.NotificationDeliveryStatus;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.email.EmailTemplateRenderer;
import com.mentormarketplace.notification.email.RenderedEmail;
import com.mentormarketplace.notification.model.InAppNotification;
import com.mentormarketplace.notification.model.NotificationDelivery;
import com.mentormarketplace.notification.model.UserNotificationPreference;
import com.mentormarketplace.notification.repository.InAppNotificationRepository;
import com.mentormarketplace.notification.repository.NotificationDeliveryRepository;
import com.mentormarketplace.notification.repository.UserNotificationPreferenceRepository;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import java.io.InputStream;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Central notification facade. Business services emit events here; this service
 * decides channels, persists delivery records, and never fails the caller transaction.
 */
@Service
public class NotificationService implements NotificationPort {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final InAppNotificationRepository inAppRepository;
    private final NotificationDeliveryRepository deliveryRepository;
    private final UserNotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final EmailTemplateRenderer emailTemplateRenderer;
    private final JavaMailSender mailSender;
    private final MailNotificationProperties mailProperties;
    private final NotificationProperties notificationProperties;
    private final NotificationEmailDispatcher asyncSender;

    public NotificationService(
            InAppNotificationRepository inAppRepository,
            NotificationDeliveryRepository deliveryRepository,
            UserNotificationPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            EmailTemplateRenderer emailTemplateRenderer,
            JavaMailSender mailSender,
            MailNotificationProperties mailProperties,
            NotificationProperties notificationProperties,
            NotificationEmailDispatcher asyncSender
    ) {
        this.inAppRepository = inAppRepository;
        this.deliveryRepository = deliveryRepository;
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.emailTemplateRenderer = emailTemplateRenderer;
        this.mailSender = mailSender;
        this.mailProperties = mailProperties;
        this.notificationProperties = notificationProperties;
        this.asyncSender = asyncSender;
    }

    /**
     * Emit a notification event. Safe to call inside a business transaction —
     * email send is deferred until after commit. Uses {@code REQUIRES_NEW} so a
     * delivery-table failure never marks the caller's transaction rollback-only.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notify(NotificationDispatchRequest request) {
        if (request == null) {
            return;
        }
        if (request.recipientUserIds().isEmpty() && request.recipientEmails().isEmpty()) {
            return;
        }
        try {
            Set<NotificationChannel> channels = NotificationChannelPolicy.channelsFor(request.eventType());
            for (UUID userId : request.recipientUserIds()) {
                if (userId == null) {
                    continue;
                }
                User user = userRepository.findById(userId).orElse(null);
                if (user == null) {
                    log.warn("Skipping notification {} — user {} not found", request.eventType(), userId);
                    continue;
                }
                if (channels.contains(NotificationChannel.IN_APP)) {
                    createInApp(user, request);
                }
                if (channels.contains(NotificationChannel.EMAIL)) {
                    queueEmail(user, request);
                }
                if (channels.contains(NotificationChannel.CALENDAR)) {
                    recordCalendarChannel(user, request);
                }
            }
            if (channels.contains(NotificationChannel.EMAIL)) {
                for (String email : request.recipientEmails()) {
                    if (email == null || email.isBlank()) {
                        continue;
                    }
                    queueEmailToAddress(email.trim(), request);
                }
            }
        } catch (Exception ex) {
            // Never break booking/payment/etc.
            log.error("Notification dispatch failed for {}: {}", request.eventType(), ex.getMessage(), ex);
        }
    }

    @Override
    @Transactional
    public void retryEmailDelivery(UUID deliveryId) {
        NotificationDelivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found: " + deliveryId));
        if (delivery.getChannel() != NotificationChannel.EMAIL) {
            throw new IllegalArgumentException("Only EMAIL deliveries can be retried");
        }
        if (delivery.getStatus() != NotificationDeliveryStatus.FAILED
                && delivery.getStatus() != NotificationDeliveryStatus.PENDING) {
            throw new IllegalArgumentException("Delivery is not in a retryable state: " + delivery.getStatus());
        }
        if (delivery.getRetryCount() >= notificationProperties.maxEmailRetries()) {
            throw new IllegalArgumentException("Max retries reached for delivery " + deliveryId);
        }
        delivery.setRetryCount(delivery.getRetryCount() + 1);
        delivery.setStatus(NotificationDeliveryStatus.PENDING);
        delivery.setFailureReason(null);
        delivery.setUpdatedAt(Instant.now());
        deliveryRepository.save(delivery);
        scheduleSend(delivery.getId());
    }

    void sendEmailNow(UUID deliveryId) {
        NotificationDelivery delivery = deliveryRepository.findById(deliveryId).orElse(null);
        if (delivery == null || delivery.getChannel() != NotificationChannel.EMAIL) {
            return;
        }
        if (delivery.getStatus() == NotificationDeliveryStatus.SENT
                || delivery.getStatus() == NotificationDeliveryStatus.SKIPPED) {
            return;
        }
        delivery.setStatus(NotificationDeliveryStatus.SENDING);
        delivery.setUpdatedAt(Instant.now());
        deliveryRepository.save(delivery);

        if (!mailProperties.isSmtpConfigured()) {
            markFailed(delivery, "SMTP not configured");
            return;
        }
        if (delivery.getRecipientAddress() == null || delivery.getRecipientAddress().isBlank()) {
            markFailed(delivery, "Recipient email missing");
            return;
        }

        try {
            String html = delivery.getHtmlBody();
            String plain = delivery.getPlainBody();
            String subject = delivery.getSubject();
            if (html == null || plain == null || subject == null) {
                RenderedEmail rendered = emailTemplateRenderer.render(
                        delivery.getEventType(),
                        Map.of(
                                "headline", subject == null ? "Update from MentiMentor" : subject,
                                "body", "Open MentiMentor for details."
                        )
                );
                subject = subject != null ? subject : rendered.subject();
                html = rendered.htmlBody();
                plain = rendered.plainTextBody();
            }

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailProperties.from(), notificationProperties.fromName());
            helper.setTo(delivery.getRecipientAddress());
            helper.setSubject(subject);
            helper.setText(plain, html);
            attachInlineLogoIfNeeded(helper, html);
            mailSender.send(message);

            delivery.setStatus(NotificationDeliveryStatus.SENT);
            delivery.setSentAt(Instant.now());
            delivery.setFailureReason(null);
            delivery.setUpdatedAt(Instant.now());
            deliveryRepository.save(delivery);
            log.info(
                    "notification.email sent event={} userId={} deliveryId={}",
                    delivery.getEventType(),
                    delivery.getUserId(),
                    delivery.getId()
            );
        } catch (Exception ex) {
            markFailed(delivery, truncate(ex.getMessage(), 900));
            log.error(
                    "notification.email failed event={} deliveryId={}: {}",
                    delivery.getEventType(),
                    delivery.getId(),
                    ex.getMessage(),
                    ex
            );
        }
    }

    /**
     * Send path that keeps the originally rendered HTML/plain text for the first attempt.
     */
    void sendPreparedEmail(UUID deliveryId, RenderedEmail rendered) {
        NotificationDelivery delivery = deliveryRepository.findById(deliveryId).orElse(null);
        if (delivery == null) {
            return;
        }
        if (rendered != null) {
            delivery.setHtmlBody(rendered.htmlBody());
            delivery.setPlainBody(rendered.plainTextBody());
            delivery.setSubject(truncate(rendered.subject(), 300));
            deliveryRepository.save(delivery);
        }
        sendEmailNow(deliveryId);
    }

    private void createInApp(User user, NotificationDispatchRequest request) {
        String key = idempotencyKey(request, user.getId(), NotificationChannel.IN_APP);
        if (inAppRepository.findByIdempotencyKey(key).isPresent()) {
            return;
        }
        if (!shouldSendOptional(user.getId(), request.eventType(), NotificationChannel.IN_APP)) {
            return;
        }
        RenderedEmail preview = emailTemplateRenderer.render(request.eventType(), request.variables());
        InAppNotification n = new InAppNotification();
        n.setUserId(user.getId());
        n.setEventType(request.eventType());
        n.setTitle(truncate(preview.subject(), 200));
        n.setMessage(truncate(inAppMessage(request), 1000));
        n.setRelatedEntityType(request.relatedEntityType());
        n.setRelatedEntityId(request.relatedEntityId());
        n.setActionPath(request.actionPath());
        n.setIdempotencyKey(key);
        inAppRepository.save(n);

        NotificationDelivery delivery = baseDelivery(user, request, NotificationChannel.IN_APP, key);
        delivery.setStatus(NotificationDeliveryStatus.SENT);
        delivery.setSentAt(Instant.now());
        delivery.setSubject(n.getTitle());
        deliveryRepository.save(delivery);
    }

    private void queueEmail(User user, NotificationDispatchRequest request) {
        String key = idempotencyKey(request, user.getId(), NotificationChannel.EMAIL);

        // Avoid duplicate reminder emails when Google Calendar already owns reminders.
        if (isReminder(request.eventType())
                && request.calendarAlreadyHandled()
                && !request.forceEmailReminder()
                && !notificationProperties.emailRemindersWhenCalendarConnected()) {
            if (deliveryRepository.findByIdempotencyKey(key).isEmpty()) {
                NotificationDelivery skipped = baseDelivery(user, request, NotificationChannel.EMAIL, key);
                skipped.setStatus(NotificationDeliveryStatus.SKIPPED);
                skipped.setFailureReason("Skipped — Google Calendar reminder already configured");
                skipped.setUpdatedAt(Instant.now());
                deliveryRepository.save(skipped);
            }
            return;
        }

        Optional<NotificationDelivery> existing = deliveryRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            NotificationDeliveryStatus st = existing.get().getStatus();
            if (st == NotificationDeliveryStatus.SENT
                    || st == NotificationDeliveryStatus.PENDING
                    || st == NotificationDeliveryStatus.SENDING
                    || st == NotificationDeliveryStatus.SKIPPED) {
                return;
            }
        }

        if (!shouldSendOptional(user.getId(), request.eventType(), NotificationChannel.EMAIL)) {
            NotificationDelivery skipped = baseDelivery(user, request, NotificationChannel.EMAIL, key);
            skipped.setStatus(NotificationDeliveryStatus.SKIPPED);
            skipped.setFailureReason("Skipped by user preference");
            deliveryRepository.save(skipped);
            return;
        }

        String email = user.getEmail();
        if (email == null || email.isBlank()) {
            NotificationDelivery skipped = baseDelivery(user, request, NotificationChannel.EMAIL, key);
            skipped.setStatus(NotificationDeliveryStatus.SKIPPED);
            skipped.setFailureReason("User has no email address");
            deliveryRepository.save(skipped);
            return;
        }

        RenderedEmail rendered = emailTemplateRenderer.render(request.eventType(), request.variables());
        NotificationDelivery delivery = existing.orElseGet(() ->
                baseDelivery(user, request, NotificationChannel.EMAIL, key));
        delivery.setRecipientAddress(email.trim());
        delivery.setSubject(truncate(rendered.subject(), 300));
        delivery.setHtmlBody(rendered.htmlBody());
        delivery.setPlainBody(rendered.plainTextBody());
        delivery.setStatus(NotificationDeliveryStatus.PENDING);
        delivery.setFailureReason(null);
        delivery.setUpdatedAt(Instant.now());
        NotificationDelivery saved = deliveryRepository.save(delivery);

        final UUID deliveryId = saved.getId();
        final RenderedEmail payload = rendered;
        Runnable sendTask = () -> asyncSender.sendPrepared(deliveryId, payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendTask.run();
                }
            });
        } else {
            sendTask.run();
        }
    }

    /**
     * Queue email to an address that may not belong to an app user (ops/admin config lists).
     * Idempotency uses a stable synthetic user id derived from the email when no user exists.
     */
    private void queueEmailToAddress(String email, NotificationDispatchRequest request) {
        User matched = userRepository.findByEmailIgnoreCase(email).orElse(null);
        UUID stableUserId = matched != null
                ? matched.getId()
                : UUID.nameUUIDFromBytes(("ops-email:" + email.toLowerCase(java.util.Locale.ROOT))
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));

        String key = idempotencyKey(request, stableUserId, NotificationChannel.EMAIL);
        Optional<NotificationDelivery> existing = deliveryRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            NotificationDeliveryStatus st = existing.get().getStatus();
            if (st == NotificationDeliveryStatus.SENT
                    || st == NotificationDeliveryStatus.PENDING
                    || st == NotificationDeliveryStatus.SENDING
                    || st == NotificationDeliveryStatus.SKIPPED) {
                return;
            }
        }

        RenderedEmail rendered = emailTemplateRenderer.render(request.eventType(), request.variables());
        NotificationDelivery delivery = existing.orElseGet(() -> {
            NotificationDelivery d = new NotificationDelivery();
            d.setUserId(stableUserId);
            d.setEventType(request.eventType());
            d.setChannel(NotificationChannel.EMAIL);
            d.setRelatedEntityType(request.relatedEntityType());
            d.setRelatedEntityId(request.relatedEntityId());
            d.setIdempotencyKey(key);
            d.setRetryCount(0);
            d.setStatus(NotificationDeliveryStatus.PENDING);
            return d;
        });
        delivery.setRecipientAddress(email);
        delivery.setSubject(truncate(rendered.subject(), 300));
        delivery.setHtmlBody(rendered.htmlBody());
        delivery.setPlainBody(rendered.plainTextBody());
        delivery.setStatus(NotificationDeliveryStatus.PENDING);
        delivery.setFailureReason(null);
        delivery.setUpdatedAt(Instant.now());
        NotificationDelivery saved = deliveryRepository.save(delivery);

        final UUID deliveryId = saved.getId();
        final RenderedEmail payload = rendered;
        Runnable sendTask = () -> asyncSender.sendPrepared(deliveryId, payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendTask.run();
                }
            });
        } else {
            sendTask.run();
        }
    }

    private void recordCalendarChannel(User user, NotificationDispatchRequest request) {
        String key = idempotencyKey(request, user.getId(), NotificationChannel.CALENDAR);
        if (deliveryRepository.findByIdempotencyKey(key).isPresent()) {
            return;
        }
        NotificationDelivery delivery = baseDelivery(user, request, NotificationChannel.CALENDAR, key);
        if (request.calendarAlreadyHandled()) {
            delivery.setStatus(NotificationDeliveryStatus.SENT);
            delivery.setSentAt(Instant.now());
            delivery.setSubject("Calendar sync coordinated by booking lifecycle");
        } else {
            delivery.setStatus(NotificationDeliveryStatus.SKIPPED);
            delivery.setFailureReason("Calendar sync is handled by GoogleCalendarSyncService at the booking layer");
        }
        deliveryRepository.save(delivery);
    }

    private NotificationDelivery baseDelivery(
            User user,
            NotificationDispatchRequest request,
            NotificationChannel channel,
            String key
    ) {
        NotificationDelivery d = new NotificationDelivery();
        d.setUserId(user.getId());
        d.setEventType(request.eventType());
        d.setChannel(channel);
        d.setRelatedEntityType(request.relatedEntityType());
        d.setRelatedEntityId(request.relatedEntityId());
        d.setIdempotencyKey(key);
        d.setRetryCount(0);
        d.setStatus(NotificationDeliveryStatus.PENDING);
        return d;
    }

    private void scheduleSend(UUID deliveryId) {
        Runnable task = () -> asyncSender.send(deliveryId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private void markFailed(NotificationDelivery delivery, String reason) {
        delivery.setStatus(NotificationDeliveryStatus.FAILED);
        delivery.setFailureReason(reason);
        delivery.setUpdatedAt(Instant.now());
        deliveryRepository.save(delivery);
    }

    private boolean shouldSendOptional(UUID userId, NotificationEventType type, NotificationChannel channel) {
        if (NotificationChannelPolicy.isTransactionalRequired(type)) {
            return true;
        }
        UserNotificationPreference pref = preferenceRepository.findById(userId).orElse(null);
        if (pref == null) {
            return true;
        }
        if (channel == NotificationChannel.EMAIL) {
            return pref.isEmailOptionalEnabled();
        }
        if (channel == NotificationChannel.IN_APP) {
            return pref.isInAppOptionalEnabled();
        }
        return true;
    }

    private static boolean isReminder(NotificationEventType type) {
        return type == NotificationEventType.SESSION_REMINDER_24H
                || type == NotificationEventType.SESSION_REMINDER_10M;
    }

    private static String idempotencyKey(
            NotificationDispatchRequest request,
            UUID userId,
            NotificationChannel channel
    ) {
        String entity = request.relatedEntityId() == null ? "none" : request.relatedEntityId().toString();
        return request.eventType().name() + ":" + entity + ":" + userId + ":" + channel.name();
    }

    private static String inAppMessage(NotificationDispatchRequest request) {
        Map<String, String> v = request.variables();
        return switch (request.eventType()) {
            case BOOKING_CONFIRMED -> "Your session with "
                    + v.getOrDefault("mentorName", "your mentor") + " is confirmed.";
            case BOOKING_CANCELLED -> "Your session with "
                    + v.getOrDefault("mentorName", "your mentor") + " was cancelled.";
            case BOOKING_RESCHEDULED -> "Your session was rescheduled to "
                    + v.getOrDefault("newDate", "") + " " + v.getOrDefault("newTime", "") + ".";
            case PACKAGE_PURCHASED -> "Your " + v.getOrDefault("packageName", "package") + " is ready.";
            case MENTOR_APPROVED -> "Your mentor profile has been approved.";
            case MENTOR_INFO_REQUIRED -> "Action needed on your mentor profile.";
            case PAYMENT_SUCCESSFUL -> "Payment received.";
            case GOOGLE_CALENDAR_REAUTH_REQUIRED -> "Reconnect your Google Calendar.";
            case SESSION_REMINDER_24H -> "Your session is tomorrow.";
            case SESSION_REMINDER_10M -> "Your session starts in 10 minutes.";
            default -> v.getOrDefault("headline", v.getOrDefault("body", "You have a new update."));
        };
    }

    private void attachInlineLogoIfNeeded(MimeMessageHelper helper, String html) throws Exception {
        if (html == null || !html.contains("cid:" + NotificationProperties.INLINE_LOGO_CONTENT_ID)) {
            return;
        }
        ClassPathResource logo = new ClassPathResource(NotificationProperties.INLINE_LOGO_RESOURCE);
        if (!logo.exists()) {
            log.warn("Inline email logo missing on classpath: {}", NotificationProperties.INLINE_LOGO_RESOURCE);
            return;
        }
        try (InputStream in = logo.getInputStream()) {
            helper.addInline(
                    NotificationProperties.INLINE_LOGO_CONTENT_ID,
                    new org.springframework.core.io.ByteArrayResource(in.readAllBytes()) {
                        @Override
                        public String getFilename() {
                            return "mentimentor-logo-email.png";
                        }
                    },
                    "image/png"
                );
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
