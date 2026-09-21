package com.mentormarketplace.mentor.availability.schedule.controller;

import com.mentormarketplace.mentor.availability.schedule.dto.BookableSlotsData;
import com.mentormarketplace.mentor.availability.schedule.dto.ReplaceWeeklyAvailabilityRequest;
import com.mentormarketplace.mentor.availability.schedule.dto.WeeklyAvailabilityData;
import com.mentormarketplace.mentor.availability.schedule.service.BookableSlotPort;
import com.mentormarketplace.mentor.availability.schedule.service.WeeklyAvailabilityService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class MentorScheduleController {

    private final WeeklyAvailabilityService weeklyAvailabilityService;
    private final BookableSlotPort bookableSlotService;

    public MentorScheduleController(
            WeeklyAvailabilityService weeklyAvailabilityService,
            BookableSlotPort bookableSlotService
    ) {
        this.weeklyAvailabilityService = weeklyAvailabilityService;
        this.bookableSlotService = bookableSlotService;
    }

    @GetMapping("/mentors/me/weekly-availability")
    public ResponseEntity<Map<String, WeeklyAvailabilityData>> myWeeklyAvailability() {
        return ResponseEntity.ok(Map.of(
                "data", weeklyAvailabilityService.getForMentorUser(currentUserId())));
    }

    @PutMapping("/mentors/me/weekly-availability")
    public ResponseEntity<Map<String, WeeklyAvailabilityData>> replaceMyWeeklyAvailability(
            @Valid @RequestBody ReplaceWeeklyAvailabilityRequest request
    ) {
        return ResponseEntity.ok(Map.of(
                "data", weeklyAvailabilityService.replaceForMentorUser(currentUserId(), request)));
    }

    @GetMapping("/mentors/{mentorId}/weekly-availability")
    public ResponseEntity<Map<String, WeeklyAvailabilityData>> mentorWeeklyAvailability(
            @PathVariable UUID mentorId
    ) {
        return ResponseEntity.ok(Map.of("data", weeklyAvailabilityService.getForMentor(mentorId)));
    }

    @GetMapping("/mentors/{mentorId}/bookable-slots")
    public ResponseEntity<Map<String, BookableSlotsData>> bookableSlots(
            @PathVariable UUID mentorId,
            @RequestParam Instant from,
            @RequestParam Instant to
    ) {
        return ResponseEntity.ok(Map.of(
                "data", bookableSlotService.listBookableSlots(mentorId, from, to)));
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
