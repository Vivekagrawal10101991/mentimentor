package com.mentormarketplace.progress;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in student's own results and payments. Parents use ParentPortalController. */
@RestController
@RequestMapping("/progress")
public class ProgressController {

    private final ProgressService progress;
    private final PaymentHistoryService payments;

    public ProgressController(ProgressService progress, PaymentHistoryService payments) {
        this.progress = progress;
        this.payments = payments;
    }

    @GetMapping
    public ProgressDtos.Progress progress(
            @RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal UUID callerUserId) {
        return progress.progress(callerUserId, days);
    }

    @GetMapping("/payments")
    public List<ProgressDtos.PaymentRow> payments(@AuthenticationPrincipal UUID callerUserId) {
        return payments.list(callerUserId);
    }

    @GetMapping("/payments/{paymentId}/receipt")
    public ProgressDtos.Receipt receipt(
            @PathVariable UUID paymentId, @AuthenticationPrincipal UUID callerUserId) {
        return payments.receipt(callerUserId, paymentId);
    }
}
