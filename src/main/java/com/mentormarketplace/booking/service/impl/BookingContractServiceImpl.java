package com.mentormarketplace.booking.service.impl;

import com.mentormarketplace.booking.IdempotencyService;
import com.mentormarketplace.booking.dto.BookingResponse;
import com.mentormarketplace.booking.dto.CreateBookingRequest;
import com.mentormarketplace.booking.dto.StartBookingRequest;
import com.mentormarketplace.booking.dto.contract.BookingEnvelope;
import com.mentormarketplace.booking.dto.contract.CancelBookingRequest;
import com.mentormarketplace.booking.dto.contract.CompleteSessionRequest;
import com.mentormarketplace.booking.dto.contract.CreateBookingContractRequest;
import com.mentormarketplace.booking.dto.contract.EndSessionData;
import com.mentormarketplace.booking.dto.contract.EndSessionEnvelope;
import com.mentormarketplace.booking.dto.contract.EndSessionRequest;
import com.mentormarketplace.booking.dto.contract.JoinSessionData;
import com.mentormarketplace.booking.dto.contract.JoinSessionEnvelope;
import com.mentormarketplace.booking.dto.contract.MeetingLinkRequest;
import com.mentormarketplace.booking.dto.contract.RescheduleBookingRequest;
import com.mentormarketplace.booking.dto.contract.SessionReportData;
import com.mentormarketplace.booking.dto.contract.SessionReportEnvelope;
import com.mentormarketplace.booking.dto.contract.SessionReportRequest;
import com.mentormarketplace.booking.dto.contract.SessionStartData;
import com.mentormarketplace.booking.dto.contract.SessionStartEnvelope;
import com.mentormarketplace.booking.dto.contract.StartSessionOtpRequest;
import com.mentormarketplace.booking.meeting.MeetingProviderService;
import com.mentormarketplace.booking.meeting.SessionJoinWindowCalculator;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.BookingType;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.model.SessionMode;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.model.SessionReportCategory;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.booking.service.BookingContractMapper;
import com.mentormarketplace.booking.service.BookingContractService;
import com.mentormarketplace.booking.service.BookingService;
import com.mentormarketplace.calendar.service.GoogleCalendarSyncPort;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.mentor.availability.schedule.service.BookableSlotPort;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.NotificationRelatedEntityType;
import com.mentormarketplace.notification.dto.NotificationDispatchRequest;
import com.mentormarketplace.notification.service.NotificationPort;
import com.mentormarketplace.notification.support.BookingNotificationVariables;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingContractServiceImpl implements BookingContractService {

    private final BookingService bookingService;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentProperties paymentProperties;
    private final IdempotencyService idempotencyService;
    private final LearningPackageService learningPackageService;
    private final MeetingProviderService meetingProviderService;
    private final SessionJoinWindowCalculator joinWindowCalculator;
    private final SessionReportRepository sessionReportRepository;
    private final UserRepository userRepository;
    private final BookableSlotPort bookableSlotService;
    private final GoogleCalendarSyncPort googleCalendarSyncService;
    private final NotificationPort notificationService;
    private final BookingNotificationVariables bookingNotificationVariables;

    public BookingContractServiceImpl(
            BookingService bookingService,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            PaymentProperties paymentProperties,
            IdempotencyService idempotencyService,
            LearningPackageService learningPackageService,
            MeetingProviderService meetingProviderService,
            SessionJoinWindowCalculator joinWindowCalculator,
            SessionReportRepository sessionReportRepository,
            UserRepository userRepository,
            BookableSlotPort bookableSlotService,
            GoogleCalendarSyncPort googleCalendarSyncService,
            @Lazy NotificationPort notificationService,
            BookingNotificationVariables bookingNotificationVariables
    ) {
        this.bookingService = bookingService;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.paymentProperties = paymentProperties;
        this.idempotencyService = idempotencyService;
        this.learningPackageService = learningPackageService;
        this.meetingProviderService = meetingProviderService;
        this.joinWindowCalculator = joinWindowCalculator;
        this.sessionReportRepository = sessionReportRepository;
        this.userRepository = userRepository;
        this.bookableSlotService = bookableSlotService;
        this.googleCalendarSyncService = googleCalendarSyncService;
        this.notificationService = notificationService;
        this.bookingNotificationVariables = bookingNotificationVariables;
    }

    @Override
    @Transactional
    public BookingEnvelope createBooking(UUID menteeId, CreateBookingContractRequest request, String idempotencyKey) {
        Optional<UUID> existingId = idempotencyService.getExistingBookingId(idempotencyKey);
        if (existingId.isPresent()) {
            Booking existing = bookingRepository.findById(existingId.get())
                    .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + existingId.get()));
            return toViewerEnvelope(existing, menteeId);
        }

        if (request.packageId() == null && request.purchasedLearningPackageId() == null) {
            throw new BadRequestException("Either packageId or purchasedLearningPackageId is required");
        }
        if (request.packageId() != null && request.purchasedLearningPackageId() != null) {
            throw new BadRequestException("Provide only one of packageId or purchasedLearningPackageId");
        }

        BookingType type = parseBookingType(request.bookingType());
        if (type == BookingType.SCHEDULED && request.scheduledStartTime() == null) {
            throw new BadRequestException("scheduledStartTime is required when bookingType=scheduled");
        }
        if (type == BookingType.INSTANT && request.scheduledStartTime() != null) {
            throw new BadRequestException("scheduledStartTime must be null for instant booking");
        }

        if (type == BookingType.SCHEDULED) {
            bookableSlotService.assertSlotAvailable(
                    request.mentorId(), request.scheduledStartTime(), null);
        }

        SessionMode mode = parseSessionMode(request.sessionMode());

        if (request.purchasedLearningPackageId() != null) {
            learningPackageService.redeemOneClass(
                    request.purchasedLearningPackageId(),
                    menteeId,
                    request.mentorId()
            );
        }

        CreateBookingRequest legacy = new CreateBookingRequest(
                menteeId,
                request.mentorId(),
                type,
                request.scheduledStartTime()
        );
        BookingResponse created = bookingService.createBooking(legacy);

        Booking booking = bookingRepository.findById(created.id()).orElseThrow();
        booking.setPackageId(request.packageId());
        booking.setPurchasedLearningPackageId(request.purchasedLearningPackageId());
        booking.setSessionMode(mode);
        booking.setNotes(request.notes());
        if (request.purchasedLearningPackageId() != null) {
            // Already paid via package purchase — ready to start session.
            booking.setStatus(BookingStatus.confirmed);
            booking.setTotalAmount(BigDecimal.ZERO);
        }
        if (booking.getSessionStartOtpIssuedAt() == null) {
            booking.setSessionStartOtpIssuedAt(Instant.now());
        }
        bookingRepository.save(booking);

        // Re-check slot under write path to reduce race between two learners.
        if (type == BookingType.SCHEDULED) {
            try {
                bookableSlotService.assertSlotAvailable(
                        request.mentorId(), request.scheduledStartTime(), booking.getId());
            } catch (BadRequestException conflict) {
                booking.setStatus(BookingStatus.cancelled);
                booking.setCancelledAt(Instant.now());
                booking.setCancellationReason("Slot conflict");
                bookingRepository.save(booking);
                throw conflict;
            }
        }

        if (booking.getStatus() == BookingStatus.confirmed) {
            booking = googleCalendarSyncService.syncBooking(booking);
            emitBookingNotification(booking, NotificationEventType.BOOKING_CONFIRMED, true, null);
        } else {
            emitBookingNotification(booking, NotificationEventType.BOOKING_REQUESTED, false, null);
        }

        idempotencyService.remember(idempotencyKey, booking.getId());
        return toViewerEnvelope(booking, menteeId);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingEnvelope getBooking(UUID bookingId, UUID userId) {
        Booking booking = requireParticipantBooking(bookingId, userId);
        return toViewerEnvelope(booking, userId);
    }

    @Override
    @Transactional
    public SessionStartEnvelope startSessionWithOtp(UUID bookingId, UUID actorUserId, StartSessionOtpRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        String role = request.actorRole().toLowerCase();
        if ("mentor".equals(role)) {
            if (!Objects.equals(booking.getMentor().getUser().getId(), actorUserId)) {
                throw new BadRequestException("actor does not match mentor for this booking");
            }
        } else if ("mentee".equals(role)) {
            if (!Objects.equals(booking.getMentee().getId(), actorUserId)) {
                throw new BadRequestException("actor does not match mentee for this booking");
            }
        } else {
            throw new BadRequestException("actorRole must be mentor or mentee");
        }

        StartBookingRequest legacy = new StartBookingRequest(
                bookingId,
                booking.getMentor().getId(),
                request.otpCode()
        );
        bookingService.startBooking(legacy);

        Booking updated = bookingRepository.findById(bookingId).orElseThrow();
        SessionStartData data = new SessionStartData(
                updated.getId(),
                BookingContractMapper.toApiStatus(updated.getStatus()),
                List.of(role),
                true,
                updated.getStartTime()
        );
        return new SessionStartEnvelope(data);
    }

    @Override
    @Transactional
    public EndSessionEnvelope endSession(UUID bookingId, UUID actorUserId, EndSessionRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        String endedBy = request.endedBy().toLowerCase();
        if ("system".equals(endedBy)) {
            throw new BadRequestException("system-ended sessions are not supported via this API");
        }
        if ("mentor".equals(endedBy)) {
            if (!Objects.equals(booking.getMentor().getUser().getId(), actorUserId)) {
                throw new BadRequestException("endedBy mentor does not match authenticated user");
            }
        } else if ("mentee".equals(endedBy)) {
            if (!Objects.equals(booking.getMentee().getId(), actorUserId)) {
                throw new BadRequestException("endedBy mentee does not match authenticated user");
            }
        } else {
            throw new BadRequestException("endedBy must be mentor or mentee");
        }

        return finalizeCompletion(booking);
    }

    @Override
    @Transactional
    public BookingEnvelope setMeetingLink(UUID bookingId, UUID actorUserId, MeetingLinkRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!Objects.equals(booking.getMentor().getUser().getId(), actorUserId)) {
            // Hide existence from other mentors / unrelated users.
            throw new ResourceNotFoundException("Booking not found: " + bookingId);
        }

        if (booking.getStatus() != BookingStatus.payment_pending
                && booking.getStatus() != BookingStatus.confirmed
                && booking.getStatus() != BookingStatus.started) {
            throw new BadRequestException(
                    "Meeting link can only be set for upcoming or in-progress sessions; current status: "
                            + booking.getStatus()
            );
        }

        String normalized = meetingProviderService.normalizeAndValidateMeetingUrl(request.meetingUrl());
        booking.setMeetingProvider(meetingProviderService.provider());
        booking.setMeetingUrl(normalized);
        Booking saved = bookingRepository.save(booking);
        return toViewerEnvelope(saved, actorUserId);
    }

    @Override
    @Transactional
    public JoinSessionEnvelope joinSession(UUID bookingId, UUID actorUserId) {
        Booking booking = requireParticipantBooking(bookingId, actorUserId);
        Instant now = Instant.now();
        SessionJoinWindowCalculator.JoinWindow window = joinWindowCalculator.compute(booking, now);

        String role = BookingContractMapper.resolveViewerRole(booking, actorUserId);
        boolean statusAllows = booking.getStatus() == BookingStatus.confirmed
                || booking.getStatus() == BookingStatus.started;
        boolean hasLink = booking.hasMeetingLink();
        boolean canJoin = statusAllows && hasLink && window.canJoinByTime();

        String blockedReason = null;
        if (booking.getStatus() == BookingStatus.cancelled) {
            blockedReason = "cancelled";
            canJoin = false;
        } else if (!statusAllows) {
            blockedReason = "status";
        } else if (!hasLink) {
            blockedReason = "missing_link";
        } else if (!window.canJoinByTime()) {
            blockedReason = window.reason();
        }

        Instant joinedAt = null;
        if (canJoin) {
            if (booking.getStatus() == BookingStatus.confirmed) {
                booking.setStatus(BookingStatus.started);
                if (booking.getStartTime() == null) {
                    booking.setStartTime(now);
                }
            }
            if ("mentor".equals(role)) {
                if (booking.getMentorJoinedAt() == null) {
                    booking.setMentorJoinedAt(now);
                }
                joinedAt = booking.getMentorJoinedAt();
            } else if ("mentee".equals(role)) {
                if (booking.getMenteeJoinedAt() == null) {
                    booking.setMenteeJoinedAt(now);
                }
                joinedAt = booking.getMenteeJoinedAt();
            }
            booking = bookingRepository.save(booking);
        }

        JoinSessionData data = new JoinSessionData(
                booking.getId(),
                BookingContractMapper.toApiStatus(booking.getStatus()),
                canJoin,
                blockedReason,
                canJoin ? booking.getMeetingUrl() : null,
                joinedAt,
                now
        );
        return new JoinSessionEnvelope(data);
    }

    @Override
    @Transactional
    public EndSessionEnvelope completeSession(UUID bookingId, UUID actorUserId, CompleteSessionRequest request) {
        Booking booking = requireParticipantBooking(bookingId, actorUserId);
        String role = request.actorRole().toLowerCase();
        if ("mentor".equals(role)) {
            if (!Objects.equals(booking.getMentor().getUser().getId(), actorUserId)) {
                throw new BadRequestException("actorRole mentor does not match authenticated user");
            }
        } else if ("mentee".equals(role)) {
            if (!Objects.equals(booking.getMentee().getId(), actorUserId)) {
                throw new BadRequestException("actorRole mentee does not match authenticated user");
            }
        } else {
            throw new BadRequestException("actorRole must be mentor or mentee");
        }

        if (booking.getStatus() == BookingStatus.completed) {
            throw new BadRequestException("Session already completed");
        }
        if (booking.getStatus() != BookingStatus.started
                && !(booking.getStatus() == BookingStatus.confirmed && booking.hasMeetingLink())) {
            throw new BadRequestException(
                    "Session cannot be completed from status: " + booking.getStatus()
            );
        }

        if (booking.getStatus() == BookingStatus.confirmed) {
            booking.setStatus(BookingStatus.started);
            if (booking.getStartTime() == null) {
                Instant start = booking.getScheduledTime() != null
                        ? booking.getScheduledTime()
                        : Instant.now().minus(Duration.ofMinutes(1));
                booking.setStartTime(start);
            }
            booking = bookingRepository.save(booking);
        }

        return finalizeCompletion(booking);
    }

    @Override
    @Transactional
    public SessionReportEnvelope reportSession(UUID bookingId, UUID actorUserId, SessionReportRequest request) {
        Booking booking = requireParticipantBooking(bookingId, actorUserId);
        User reporter = userRepository.findById(actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actorUserId));

        SessionReportCategory category = parseReportCategory(request.category());
        String details = request.details() == null ? null : request.details().trim();
        if (details != null && details.isEmpty()) {
            details = null;
        }

        SessionReport report = new SessionReport();
        report.setBooking(booking);
        report.setReporter(reporter);
        report.setCategory(category);
        report.setDetails(details);
        SessionReport saved = sessionReportRepository.save(report);

        SessionReportData data = new SessionReportData(
                saved.getId(),
                booking.getId(),
                saved.getCategory().name(),
                "received"
        );
        return new SessionReportEnvelope(data);
    }

    @Override
    @Transactional
    public BookingEnvelope rescheduleBooking(UUID bookingId, UUID actorUserId, RescheduleBookingRequest request) {
        Booking booking = requireParticipantBooking(bookingId, actorUserId);
        if (booking.getStatus() != BookingStatus.confirmed
                && booking.getStatus() != BookingStatus.payment_pending) {
            throw new BadRequestException(
                    "Only upcoming bookings can be rescheduled; status=" + booking.getStatus());
        }
        if (request.scheduledStartTime() == null) {
            throw new BadRequestException("scheduledStartTime is required");
        }
        if (!request.scheduledStartTime().isAfter(Instant.now())) {
            throw new BadRequestException("scheduledStartTime must be in the future");
        }

        bookableSlotService.assertSlotAvailable(
                booking.getMentor().getId(), request.scheduledStartTime(), booking.getId());

        Instant previousStart = booking.getScheduledTime() != null
                ? booking.getScheduledTime()
                : booking.getStartTime();
        booking.setScheduledTime(request.scheduledStartTime());
        booking.setType(BookingType.SCHEDULED);
        Booking saved = bookingRepository.save(booking);

        if (saved.getStatus() == BookingStatus.confirmed) {
            saved = googleCalendarSyncService.updateEventForReschedule(saved);
        }
        emitBookingNotification(saved, NotificationEventType.BOOKING_RESCHEDULED, true, previousStart);
        return toViewerEnvelope(saved, actorUserId);
    }

    @Override
    @Transactional
    public BookingEnvelope cancelBooking(UUID bookingId, UUID actorUserId, CancelBookingRequest request) {
        Booking booking = requireParticipantBooking(bookingId, actorUserId);
        if (booking.getStatus() == BookingStatus.cancelled) {
            return toViewerEnvelope(booking, actorUserId);
        }
        if (booking.getStatus() == BookingStatus.completed
                || booking.getStatus() == BookingStatus.started) {
            throw new BadRequestException(
                    "Cannot cancel a session that has already started or completed");
        }

        googleCalendarSyncService.cancelCalendarEvent(booking);
        booking.setStatus(BookingStatus.cancelled);
        booking.setCancelledAt(Instant.now());
        String reason = request != null ? request.reason() : null;
        if (reason != null && !reason.isBlank()) {
            booking.setCancellationReason(reason.trim().length() > 500
                    ? reason.trim().substring(0, 500)
                    : reason.trim());
        }
        Booking saved = bookingRepository.save(booking);
        emitBookingNotification(saved, NotificationEventType.BOOKING_CANCELLED, true, null);
        return toViewerEnvelope(saved, actorUserId);
    }

    private void emitBookingNotification(
            Booking booking,
            NotificationEventType eventType,
            boolean calendarHandled,
            Instant previousStart
    ) {
        try {
            List<UUID> recipients = new ArrayList<>();
            if (booking.getMentee() != null) {
                recipients.add(booking.getMentee().getId());
            }
            if (booking.getMentor() != null && booking.getMentor().getUser() != null) {
                recipients.add(booking.getMentor().getUser().getId());
            }
            Map<String, String> vars = previousStart != null
                    ? bookingNotificationVariables.forReschedule(booking, previousStart)
                    : bookingNotificationVariables.forBooking(booking);
            notificationService.notify(NotificationDispatchRequest.builder(eventType)
                    .recipients(recipients)
                    .related(NotificationRelatedEntityType.BOOKING, booking.getId())
                    .actionPath("/bookings/" + booking.getId() + "/session")
                    .variables(vars)
                    .calendarAlreadyHandled(calendarHandled)
                    .build());
        } catch (Exception ignored) {
            // Notification failures must never affect booking lifecycle.
        }
    }

    @Override
    @Transactional
    public BookingEnvelope retryCalendarSync(UUID bookingId, UUID actorUserId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        if (!Objects.equals(booking.getMentor().getUser().getId(), actorUserId)
                && !Objects.equals(booking.getMentee().getId(), actorUserId)) {
            throw new ResourceNotFoundException("Booking not found: " + bookingId);
        }
        Booking synced = googleCalendarSyncService.syncBooking(booking);
        return toViewerEnvelope(synced, actorUserId);
    }

    private EndSessionEnvelope finalizeCompletion(Booking booking) {
        if (booking.getStatus() != BookingStatus.started) {
            throw new BadRequestException("Booking must be started to end session; current status: " + booking.getStatus());
        }
        if (booking.getStartTime() == null) {
            throw new BadRequestException("Session has no start_time");
        }
        if (booking.getEndTime() != null) {
            throw new BadRequestException("Session already ended");
        }
        if (paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(booking.getId()).isPresent()) {
            throw new BadRequestException("Payment already recorded for this booking");
        }

        Instant endTime = Instant.now();
        long durationSeconds = Duration.between(booking.getStartTime(), endTime).getSeconds();
        if (durationSeconds < 0) {
            throw new BadRequestException("Invalid session duration");
        }

        booking.setEndTime(endTime);
        booking.setDurationSeconds(durationSeconds);

        if (booking.isPackageRedemption()) {
            booking.setTotalAmount(BigDecimal.ZERO);
            booking.setStatus(BookingStatus.completed);
            Booking saved = bookingRepository.save(booking);
            EndSessionData data = new EndSessionData(
                    saved.getId(),
                    "completed",
                    saved.getEndTime(),
                    0,
                    "INR"
            );
            return new EndSessionEnvelope(data);
        }

        BigDecimal hourlyRate = booking.getMentor().getHourlyRate();
        BigDecimal durationHours = BigDecimal.valueOf(durationSeconds)
                .divide(BigDecimal.valueOf(3600L), 10, RoundingMode.HALF_UP);
        BigDecimal totalAmount = hourlyRate.multiply(durationHours).setScale(0, RoundingMode.HALF_UP);

        booking.setTotalAmount(totalAmount);
        booking.setStatus(BookingStatus.completed);
        Booking saved = bookingRepository.save(booking);

        Payment payment = new Payment();
        payment.setBooking(saved);
        payment.setAmount(totalAmount);
        payment.setCurrency("INR");
        BigDecimal feePercent = paymentProperties.platformFeePercent().setScale(2, RoundingMode.HALF_UP);
        BigDecimal platformFeeAmount = totalAmount
                .multiply(feePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal mentorAmount = totalAmount.subtract(platformFeeAmount).setScale(0, RoundingMode.HALF_UP);
        payment.setPlatformFeePercent(feePercent);
        payment.setPlatformFeeAmount(platformFeeAmount);
        payment.setMentorAmount(mentorAmount);
        payment.setStatus(PaymentStatus.INITIATED);
        payment.setProvider("cashfree");
        payment.setPaymentReference("pay_" + saved.getId().toString().replace("-", ""));
        paymentRepository.save(payment);

        int billedPaise = totalAmount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
        EndSessionData data = new EndSessionData(
                saved.getId(),
                "completed",
                saved.getEndTime(),
                billedPaise,
                "INR"
        );
        return new EndSessionEnvelope(data);
    }

    private Booking requireParticipantBooking(UUID bookingId, UUID userId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        UUID menteeId = booking.getMentee().getId();
        UUID mentorUserId = booking.getMentor().getUser().getId();
        if (!Objects.equals(menteeId, userId) && !Objects.equals(mentorUserId, userId)) {
            throw new ResourceNotFoundException("Booking not found: " + bookingId);
        }
        return booking;
    }

    private BookingEnvelope toViewerEnvelope(Booking booking, UUID viewerUserId) {
        SessionJoinWindowCalculator.JoinWindow window =
                joinWindowCalculator.compute(booking, Instant.now());
        return BookingContractMapper.toEnvelope(booking, viewerUserId, window);
    }

    private static BookingType parseBookingType(String raw) {
        if (raw == null) {
            throw new BadRequestException("bookingType is required");
        }
        return switch (raw.toLowerCase()) {
            case "instant" -> BookingType.INSTANT;
            case "scheduled" -> BookingType.SCHEDULED;
            default -> throw new BadRequestException("bookingType must be instant or scheduled");
        };
    }

    private static SessionMode parseSessionMode(String raw) {
        if (raw == null) {
            throw new BadRequestException("sessionMode is required");
        }
        return switch (raw.toLowerCase()) {
            case "video" -> SessionMode.VIDEO;
            case "voice" -> SessionMode.VOICE;
            case "chat" -> SessionMode.CHAT;
            default -> throw new BadRequestException("sessionMode must be video, voice, or chat");
        };
    }

    private static SessionReportCategory parseReportCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("category is required");
        }
        String normalized = raw.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "INAPPROPRIATE_BEHAVIOUR", "INAPPROPRIATE_BEHAVIOR" -> SessionReportCategory.INAPPROPRIATE_BEHAVIOUR;
            case "HARASSMENT" -> SessionReportCategory.HARASSMENT;
            case "SAFETY_CONCERN", "SAFETY" -> SessionReportCategory.SAFETY_CONCERN;
            case "OFF_PLATFORM_COMMUNICATION", "ASKED_TO_MOVE_OFF_PLATFORM", "OFF_PLATFORM" ->
                    SessionReportCategory.OFF_PLATFORM_COMMUNICATION;
            case "TECHNICAL_ISSUE", "TECHNICAL" -> SessionReportCategory.TECHNICAL_ISSUE;
            case "OTHER" -> SessionReportCategory.OTHER;
            default -> throw new BadRequestException(
                    "category must be one of: inappropriate_behaviour, harassment, safety_concern, "
                            + "off_platform_communication, technical_issue, other"
            );
        };
    }
}
