package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.TERMINAL_PAID;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.BookingWithoutMeetDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CalendarOpsResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CalendarReauthItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CalendarSyncFailureDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.CategoryAggregateDto;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.calendar.model.MentorGoogleCalendarConnection;
import com.mentormarketplace.calendar.repository.MentorGoogleCalendarConnectionRepository;
import com.mentormarketplace.calendar.service.GoogleCalendarSyncPort;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminCalendarCategoryOpsService {

    private final MentorGoogleCalendarConnectionRepository calendarConnectionRepository;
    private final BookingRepository bookingRepository;
    private final MentorRepository mentorRepository;
    private final PaymentRepository paymentRepository;
    private final ObjectProvider<GoogleCalendarSyncPort> calendarSyncPort;
    private final AdminAuditService adminAuditService;

    public AdminCalendarCategoryOpsService(
            MentorGoogleCalendarConnectionRepository calendarConnectionRepository,
            BookingRepository bookingRepository,
            MentorRepository mentorRepository,
            PaymentRepository paymentRepository,
            ObjectProvider<GoogleCalendarSyncPort> calendarSyncPort,
            AdminAuditService adminAuditService
    ) {
        this.calendarConnectionRepository = calendarConnectionRepository;
        this.bookingRepository = bookingRepository;
        this.mentorRepository = mentorRepository;
        this.paymentRepository = paymentRepository;
        this.calendarSyncPort = calendarSyncPort;
        this.adminAuditService = adminAuditService;
    }

    @Transactional(readOnly = true)
    public CalendarOpsResponse calendarOverview() {
        List<CalendarReauthItemDto> reauth = calendarConnectionRepository
                .findRequiresReauth(PageRequest.of(0, 100))
                .stream()
                .map(this::toReauth)
                .toList();
        List<CalendarSyncFailureDto> failures = bookingRepository
                .findCalendarSyncFailures(PageRequest.of(0, 100))
                .stream()
                .map(b -> new CalendarSyncFailureDto(
                        b.getId(),
                        b.getMentor() != null ? b.getMentor().getId() : null,
                        displayName(b.getMentor()),
                        b.getCalendarSyncError(),
                        b.getScheduledTime()
                ))
                .toList();
        List<BookingWithoutMeetDto> withoutMeet = bookingRepository
                .findSessionsWithoutMeet(PageRequest.of(0, 100))
                .stream()
                .map(b -> new BookingWithoutMeetDto(
                        b.getId(),
                        b.getMentor() != null ? b.getMentor().getId() : null,
                        displayName(b.getMentor()),
                        b.getStatus() != null ? b.getStatus().name() : null,
                        b.getScheduledTime()
                ))
                .toList();
        return new CalendarOpsResponse(reauth, failures, withoutMeet);
    }

    @Transactional
    public Booking retrySync(UUID bookingId, AdminActor actor, String ip) {
        GoogleCalendarSyncPort sync = calendarSyncPort.getIfAvailable();
        if (sync == null) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED, "Calendar sync is not available");
        }
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        Booking updated = sync.syncBooking(booking);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "CALENDAR_SYNC_RETRY",
                "BOOKING",
                bookingId.toString(),
                booking.getCalendarSyncStatus() != null ? booking.getCalendarSyncStatus().name() : null,
                updated.getCalendarSyncStatus() != null ? updated.getCalendarSyncStatus().name() : null,
                null,
                ip
        );
        return updated;
    }

    @Transactional
    public void resolveIssue(UUID bookingId, String note, AdminActor actor, String ip) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        String oldError = booking.getCalendarSyncError();
        booking.setCalendarSyncError(null);
        bookingRepository.save(booking);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "CALENDAR_ISSUE_RESOLVED",
                "BOOKING",
                bookingId.toString(),
                oldError,
                note,
                note,
                ip
        );
    }

    @Transactional(readOnly = true)
    public List<CategoryAggregateDto> categories() {
        Map<String, long[]> mentorCounts = new HashMap<>();
        for (Mentor mentor : mentorRepository.findAll()) {
            if (mentor.getExpertise() == null) {
                continue;
            }
            for (MentorExpertise e : mentor.getExpertise()) {
                if (e.getCategory() == null || e.getCategory().isBlank()) {
                    continue;
                }
                mentorCounts.computeIfAbsent(e.getCategory(), k -> new long[1])[0]++;
            }
        }

        Map<String, Long> bookingCounts = new HashMap<>();
        Map<String, BigDecimal> revenue = new HashMap<>();
        for (Booking booking : bookingRepository.findAll()) {
            Mentor mentor = booking.getMentor();
            if (mentor == null || mentor.getExpertise() == null || mentor.getExpertise().isEmpty()) {
                continue;
            }
            String category = mentor.getExpertise().get(0).getCategory();
            if (category == null || category.isBlank()) {
                continue;
            }
            bookingCounts.merge(category, 1L, Long::sum);
            Payment payment = paymentRepository.findTopByBooking_IdOrderByCreatedAtDesc(booking.getId()).orElse(null);
            if (payment != null && payment.getStatus() != null && TERMINAL_PAID.contains(payment.getStatus())) {
                revenue.merge(category, payment.getPlatformFeeAmount() != null
                        ? payment.getPlatformFeeAmount()
                        : BigDecimal.ZERO, BigDecimal::add);
            }
        }

        List<CategoryAggregateDto> result = new ArrayList<>();
        for (String category : mentorCounts.keySet()) {
            result.add(new CategoryAggregateDto(
                    category,
                    mentorCounts.get(category)[0],
                    bookingCounts.getOrDefault(category, 0L),
                    revenue.getOrDefault(category, BigDecimal.ZERO)
            ));
        }
        result.sort((a, b) -> Long.compare(b.mentorCount(), a.mentorCount()));
        return result;
    }

    private CalendarReauthItemDto toReauth(MentorGoogleCalendarConnection c) {
        return new CalendarReauthItemDto(
                c.getId(),
                c.getMentor() != null ? c.getMentor().getId() : null,
                displayName(c.getMentor()),
                c.getGoogleEmail(),
                c.getLastError(),
                c.getUpdatedAt()
        );
    }
}
