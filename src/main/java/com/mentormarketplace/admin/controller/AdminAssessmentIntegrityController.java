package com.mentormarketplace.admin.controller;

import com.mentormarketplace.mentor.assessment.dto.AssessmentIntegrityAnalyticsResponse;
import com.mentormarketplace.mentor.assessment.dto.MentorAssessmentIntegrityResponse;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.service.AssessmentIntegrityService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only assessment integrity signals. Not for pricing or mentor-facing surfaces.
 */
@RestController
@RequestMapping("/admin")
public class AdminAssessmentIntegrityController {

    private final AssessmentIntegrityService integrityService;

    public AdminAssessmentIntegrityController(AssessmentIntegrityService integrityService) {
        this.integrityService = integrityService;
    }

    @GetMapping("/mentors/{mentorId}/assessment-integrity")
    public ResponseEntity<MentorAssessmentIntegrityResponse> mentorIntegrity(
            @PathVariable UUID mentorId
    ) {
        return ResponseEntity.ok(integrityService.getMentorIntegrity(mentorId));
    }

    @GetMapping("/assessment-integrity/analytics")
    public ResponseEntity<AssessmentIntegrityAnalyticsResponse> analytics(
            @RequestParam(required = false) AssessmentType assessmentType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) UUID mentorId
    ) {
        return ResponseEntity.ok(integrityService.analytics(assessmentType, from, to, mentorId));
    }
}
