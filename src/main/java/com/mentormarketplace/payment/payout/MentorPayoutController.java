package com.mentormarketplace.payment.payout;

import com.mentormarketplace.payment.payout.dto.MentorPayoutProfileEnvelope;
import com.mentormarketplace.payment.payout.dto.UpsertMentorPayoutRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/mentors/me/payouts")
public class MentorPayoutController {

    private final MarketplacePayoutService marketplacePayoutService;

    public MentorPayoutController(MarketplacePayoutService marketplacePayoutService) {
        this.marketplacePayoutService = marketplacePayoutService;
    }

    @GetMapping
    public ResponseEntity<MentorPayoutProfileEnvelope> get() {
        return ResponseEntity.ok(new MentorPayoutProfileEnvelope(
                marketplacePayoutService.getMyPayoutProfile(currentUserId())
        ));
    }

    @PutMapping
    public ResponseEntity<MentorPayoutProfileEnvelope> upsert(@Valid @RequestBody UpsertMentorPayoutRequest request) {
        return ResponseEntity.ok(new MentorPayoutProfileEnvelope(
                marketplacePayoutService.upsertAndLinkVendor(currentUserId(), request)
        ));
    }

    @PostMapping("/refresh")
    public ResponseEntity<MentorPayoutProfileEnvelope> refresh() {
        return ResponseEntity.ok(new MentorPayoutProfileEnvelope(
                marketplacePayoutService.refreshVendorStatus(currentUserId())
        ));
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return UUID.fromString(auth.getPrincipal().toString());
    }
}
