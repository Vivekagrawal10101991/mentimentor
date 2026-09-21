package com.mentormarketplace.payment.controller;

import com.mentormarketplace.payment.service.CashfreeWebhookService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/webhooks/cashfree")
public class CashfreeWebhookController {

    private final CashfreeWebhookService cashfreeWebhookService;

    public CashfreeWebhookController(CashfreeWebhookService cashfreeWebhookService) {
        this.cashfreeWebhookService = cashfreeWebhookService;
    }

    @PostMapping
    public ResponseEntity<Void> handle(
            @RequestHeader(value = "x-webhook-signature", required = false) String signature,
            @RequestHeader(value = "x-webhook-timestamp", required = false) String timestamp,
            @RequestBody String rawBody
    ) {
        cashfreeWebhookService.handle(signature, timestamp, rawBody);
        return ResponseEntity.ok().build();
    }
}
