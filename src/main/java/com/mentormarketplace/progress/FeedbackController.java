package com.mentormarketplace.progress;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/class-feedback")
public class FeedbackController {

    private final FeedbackService service;

    public FeedbackController(FeedbackService service) {
        this.service = service;
    }

    @GetMapping
    public FeedbackDtos.Overview overview(@AuthenticationPrincipal UUID callerUserId) {
        return service.overview(callerUserId);
    }

    @PutMapping("/{bookingId}")
    public FeedbackDtos.Given rate(
            @PathVariable UUID bookingId,
            @Valid @RequestBody FeedbackDtos.RateRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        return service.rate(callerUserId, bookingId, request);
    }
}
