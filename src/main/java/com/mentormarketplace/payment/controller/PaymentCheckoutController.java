package com.mentormarketplace.payment.controller;

import com.mentormarketplace.payment.dto.CheckoutSessionResponse;
import com.mentormarketplace.payment.dto.PaymentVerifyResponse;
import com.mentormarketplace.payment.service.CashfreeCheckoutService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/payments")
public class PaymentCheckoutController {

    private final CashfreeCheckoutService cashfreeCheckoutService;

    public PaymentCheckoutController(CashfreeCheckoutService cashfreeCheckoutService) {
        this.cashfreeCheckoutService = cashfreeCheckoutService;
    }

    @PostMapping("/{paymentId}/checkout")
    public ResponseEntity<CheckoutSessionResponse> checkout(@PathVariable UUID paymentId) {
        return ResponseEntity.ok(cashfreeCheckoutService.createCheckoutSession(paymentId, currentUserId()));
    }

    @PostMapping("/{paymentId}/verify")
    public ResponseEntity<PaymentVerifyResponse> verify(@PathVariable UUID paymentId) {
        return ResponseEntity.ok(cashfreeCheckoutService.verifyPayment(paymentId, currentUserId()));
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return UUID.fromString(auth.getPrincipal().toString());
    }
}
