package com.mentormarketplace.parentaccess;

import com.mentormarketplace.payment.dto.CheckoutSessionResponse;
import com.mentormarketplace.payment.dto.PaymentConfirmRequest;
import com.mentormarketplace.payment.dto.PaymentVerifyResponse;
import com.mentormarketplace.payment.service.CashfreeCheckoutService;
import com.mentormarketplace.payment.service.PaymentService;
import com.mentormarketplace.progress.PaymentHistoryService;
import com.mentormarketplace.progress.ProgressDtos;
import com.mentormarketplace.progress.ProgressService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Everything a signed-in parent can do. Each call first checks that the student is theirs. */
@RestController
@RequestMapping("/parent-portal")
public class ParentPortalController {

    private final ParentAccessService access;
    private final ProgressService progress;
    private final PaymentHistoryService payments;
    private final CashfreeCheckoutService checkout;
    private final PaymentService paymentService;

    public ParentPortalController(
            ParentAccessService access,
            ProgressService progress,
            PaymentHistoryService payments,
            CashfreeCheckoutService checkout,
            PaymentService paymentService
    ) {
        this.access = access;
        this.progress = progress;
        this.payments = payments;
        this.checkout = checkout;
        this.paymentService = paymentService;
    }

    @GetMapping("/children")
    public List<ParentAccessDtos.Child> children(@AuthenticationPrincipal UUID parentId) {
        return access.children(parentId);
    }

    @GetMapping("/children/{studentId}/progress")
    public ProgressDtos.Progress progress(
            @PathVariable UUID studentId,
            @RequestParam(defaultValue = "30") int days,
            @AuthenticationPrincipal UUID parentId
    ) {
        access.requireChild(parentId, studentId);
        return progress.progress(studentId, days);
    }

    @GetMapping("/children/{studentId}/payments")
    public List<ProgressDtos.PaymentRow> payments(
            @PathVariable UUID studentId, @AuthenticationPrincipal UUID parentId) {
        access.requireChild(parentId, studentId);
        return payments.list(studentId);
    }

    @GetMapping("/payments/{paymentId}/receipt")
    public ProgressDtos.Receipt receipt(@PathVariable UUID paymentId, @AuthenticationPrincipal UUID parentId) {
        return payments.receipt(childWhoOwes(paymentId, parentId), paymentId);
    }

    @PostMapping("/payments/{paymentId}/checkout")
    public CheckoutSessionResponse checkout(@PathVariable UUID paymentId, @AuthenticationPrincipal UUID parentId) {
        return checkout.createCheckoutSession(paymentId, childWhoOwes(paymentId, parentId));
    }

    @PostMapping("/payments/{paymentId}/verify")
    public PaymentVerifyResponse verify(@PathVariable UUID paymentId, @AuthenticationPrincipal UUID parentId) {
        return checkout.verifyPayment(paymentId, childWhoOwes(paymentId, parentId));
    }

    /** Test copies only: PaymentService refuses this unless mock payments are switched on. */
    @PostMapping("/payments/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmMock(
            @Valid @RequestBody PaymentConfirmRequest request, @AuthenticationPrincipal UUID parentId) {
        paymentService.confirmPayment(request, childWhoOwes(request.paymentId(), parentId));
    }

    private UUID childWhoOwes(UUID paymentId, UUID parentId) {
        UUID studentId = payments.studentOf(paymentId);
        access.requireChild(parentId, studentId);
        return studentId;
    }
}
