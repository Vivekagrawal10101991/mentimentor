package com.mentormarketplace.booking.controller;

import com.mentormarketplace.auth.CallerAccess;
import com.mentormarketplace.booking.dto.BookingResponse;
import com.mentormarketplace.booking.dto.CreateBookingRequest;
import com.mentormarketplace.booking.dto.EndBookingRequest;
import com.mentormarketplace.booking.dto.EndBookingResponse;
import com.mentormarketplace.booking.dto.StartBookingRequest;
import com.mentormarketplace.booking.service.BookingService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/booking")
public class BookingController {

    private final BookingService bookingService;
    private final MentorRepository mentorRepository;

    public BookingController(BookingService bookingService, MentorRepository mentorRepository) {
        this.bookingService = bookingService;
        this.mentorRepository = mentorRepository;
    }

    @PostMapping("/create")
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        CallerAccess.requireOwner(request.menteeId(), callerUserId);
        return ResponseEntity.ok(bookingService.createBooking(request));
    }

    @PostMapping("/start")
    public ResponseEntity<BookingResponse> startBooking(
            @Valid @RequestBody StartBookingRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        requireMentorAccount(request.mentorId(), callerUserId);
        return ResponseEntity.ok(bookingService.startBooking(request));
    }

    @PostMapping("/end")
    public ResponseEntity<EndBookingResponse> endBooking(
            @Valid @RequestBody EndBookingRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        requireMentorAccount(request.mentorId(), callerUserId);
        return ResponseEntity.ok(bookingService.endBooking(request));
    }

    private void requireMentorAccount(UUID mentorId, UUID callerUserId) {
        UUID callerMentorId = mentorRepository.findByUserId(callerUserId).map(Mentor::getId).orElse(null);
        CallerAccess.requireOwner(callerMentorId, mentorId);
    }
}
