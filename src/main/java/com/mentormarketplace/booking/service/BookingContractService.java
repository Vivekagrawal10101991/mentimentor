package com.mentormarketplace.booking.service;

import com.mentormarketplace.booking.dto.contract.BookingEnvelope;
import com.mentormarketplace.booking.dto.contract.CancelBookingRequest;
import com.mentormarketplace.booking.dto.contract.CompleteSessionRequest;
import com.mentormarketplace.booking.dto.contract.CreateBookingContractRequest;
import com.mentormarketplace.booking.dto.contract.EndSessionEnvelope;
import com.mentormarketplace.booking.dto.contract.EndSessionRequest;
import com.mentormarketplace.booking.dto.contract.JoinSessionEnvelope;
import com.mentormarketplace.booking.dto.contract.MeetingLinkRequest;
import com.mentormarketplace.booking.dto.contract.RescheduleBookingRequest;
import com.mentormarketplace.booking.dto.contract.SessionReportEnvelope;
import com.mentormarketplace.booking.dto.contract.SessionReportRequest;
import com.mentormarketplace.booking.dto.contract.SessionStartEnvelope;
import com.mentormarketplace.booking.dto.contract.StartSessionOtpRequest;
import java.util.UUID;

public interface BookingContractService {

    BookingEnvelope createBooking(UUID menteeId, CreateBookingContractRequest request, String idempotencyKey);

    BookingEnvelope getBooking(UUID bookingId, UUID userId);

    SessionStartEnvelope startSessionWithOtp(UUID bookingId, UUID actorUserId, StartSessionOtpRequest request);

    EndSessionEnvelope endSession(UUID bookingId, UUID actorUserId, EndSessionRequest request);

    BookingEnvelope setMeetingLink(UUID bookingId, UUID actorUserId, MeetingLinkRequest request);

    JoinSessionEnvelope joinSession(UUID bookingId, UUID actorUserId);

    EndSessionEnvelope completeSession(UUID bookingId, UUID actorUserId, CompleteSessionRequest request);

    SessionReportEnvelope reportSession(UUID bookingId, UUID actorUserId, SessionReportRequest request);

    BookingEnvelope rescheduleBooking(UUID bookingId, UUID actorUserId, RescheduleBookingRequest request);

    BookingEnvelope cancelBooking(UUID bookingId, UUID actorUserId, CancelBookingRequest request);

    BookingEnvelope retryCalendarSync(UUID bookingId, UUID actorUserId);
}
