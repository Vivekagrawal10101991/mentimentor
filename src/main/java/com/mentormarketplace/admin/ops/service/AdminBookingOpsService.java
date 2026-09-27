package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.page;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.paymentBrief;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.person;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MentorBriefDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.ReportBriefDto;
import com.mentormarketplace.admin.ops.support.AdminOpsMapping;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminBookingOpsService {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final SessionReportRepository sessionReportRepository;

    public AdminBookingOpsService(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            SessionReportRepository sessionReportRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.sessionReportRepository = sessionReportRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingListItemDto> list(
            String status,
            UUID mentorId,
            UUID menteeId,
            Instant from,
            Instant to,
            String category,
            String calendarSyncStatus,
            String paymentStatus,
            int page,
            int size
    ) {
        BookingStatus bookingStatus = parseBookingStatus(status);
        CalendarSyncStatus syncStatus = parseSyncStatus(calendarSyncStatus);
        PaymentStatus payStatus = parsePaymentStatus(paymentStatus);

        boolean hasFrom = from != null;
        boolean hasTo = to != null;
        Instant fromTs = hasFrom ? from : Instant.EPOCH;
        Instant toTs = hasTo ? to : Instant.EPOCH;

        Page<Booking> result = bookingRepository.searchAdmin(
                bookingStatus,
                mentorId,
                menteeId,
                hasFrom,
                fromTs,
                hasTo,
                toTs,
                syncStatus,
                AdminOpsMapping.blankToNull(category),
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "scheduledTime"))
        );

        List<BookingListItemDto> content = result.getContent().stream()
                .map(b -> {
                    Payment latest = paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(b.getId()).orElse(null);
                    if (payStatus != null && (latest == null || latest.getStatus() != payStatus)) {
                        return null;
                    }
                    return toListItem(b, latest);
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        if (payStatus != null) {
            return new PageResponse<>(content, page, size, content.size(), 1);
        }
        return new PageResponse<>(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public BookingDetailDto get(UUID bookingId) {
        Booking booking = bookingRepository.findByIdWithParties(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        List<Payment> payments = paymentRepository.findByBooking_Id(bookingId);
        List<SessionReport> reports = sessionReportRepository.findByBooking_Id(bookingId);

        User mentee = booking.getMentee();
        Mentor mentor = booking.getMentor();
        User mentorUser = mentor != null ? mentor.getUser() : null;

        return new BookingDetailDto(
                booking.getId(),
                booking.getStatus() != null ? booking.getStatus().name() : null,
                booking.getType() != null ? booking.getType().name() : null,
                booking.getSessionMode() != null ? booking.getSessionMode().name() : null,
                booking.getScheduledTime(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getTotalAmount(),
                booking.getNotes(),
                booking.getCancellationReason(),
                booking.getCancelledAt(),
                booking.getMeetingProvider() != null ? booking.getMeetingProvider().name() : null,
                booking.getMeetingUrl(),
                booking.getCalendarSyncStatus() != null ? booking.getCalendarSyncStatus().name() : null,
                booking.getCalendarSyncError(),
                booking.getCalendarSyncedAt(),
                booking.getGoogleCalendarEventId(),
                booking.getGoogleMeetConferenceId(),
                person(mentee),
                mentor == null ? null : new MentorBriefDto(
                        mentor.getId(),
                        mentorUser != null ? mentorUser.getFirstName() : null,
                        mentorUser != null ? mentorUser.getLastName() : null,
                        mentorUser != null ? mentorUser.getEmail() : null
                ),
                payments.stream().map(p -> paymentBrief(p)).toList(),
                reports.stream()
                        .map(r -> new ReportBriefDto(
                                r.getId(),
                                r.getCategory() != null ? r.getCategory().name() : null,
                                r.getStatus() != null ? r.getStatus().name() : null,
                                r.getPriority() != null ? r.getPriority().name() : null,
                                r.getCreatedAt()
                        ))
                        .toList()
        );
    }

    public BookingListItemDto toListItem(Booking b, Payment latest) {
        User mentee = b.getMentee();
        Mentor mentor = b.getMentor();
        return new BookingListItemDto(
                b.getId(),
                b.getStatus() != null ? b.getStatus().name() : null,
                b.getScheduledTime(),
                mentor != null ? mentor.getId() : null,
                displayName(mentor),
                mentee != null ? mentee.getId() : null,
                displayName(mentee),
                b.getCalendarSyncStatus() != null ? b.getCalendarSyncStatus().name() : null,
                b.getTotalAmount(),
                latest != null && latest.getStatus() != null ? latest.getStatus().name() : null
        );
    }

    private static BookingStatus parseBookingStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return BookingStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid booking status");
        }
    }

    private static CalendarSyncStatus parseSyncStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return CalendarSyncStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid calendarSyncStatus");
        }
    }

    private static PaymentStatus parsePaymentStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return PaymentStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid paymentStatus");
        }
    }
}
