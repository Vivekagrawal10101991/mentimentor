package com.mentormarketplace.learningpackage.controller;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.learningpackage.dto.CreatePackagePurchaseRequest;
import com.mentormarketplace.learningpackage.dto.MentorPackageOfferingListEnvelope;
import com.mentormarketplace.learningpackage.dto.PackagePurchaseOrderEnvelope;
import com.mentormarketplace.learningpackage.dto.PublicLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.UpdateMentorPackageOfferingsRequest;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping
public class LearningPackageController {

    private final LearningPackageService learningPackageService;

    public LearningPackageController(LearningPackageService learningPackageService) {
        this.learningPackageService = learningPackageService;
    }

    @GetMapping("/mentors/me/learning-packages")
    public ResponseEntity<MentorPackageOfferingListEnvelope> getMyOfferings() {
        return ResponseEntity.ok(learningPackageService.getMyOfferings(currentUserId()));
    }

    @PutMapping("/mentors/me/learning-packages")
    public ResponseEntity<MentorPackageOfferingListEnvelope> updateMyOfferings(
            @Valid @RequestBody UpdateMentorPackageOfferingsRequest request
    ) {
        return ResponseEntity.ok(learningPackageService.updateMyOfferings(currentUserId(), request));
    }

    @GetMapping("/mentors/me/learning-packages/relationships")
    public ResponseEntity<PurchasedLearningPackageListEnvelope> mentorRelationships() {
        return ResponseEntity.ok(learningPackageService.listMentorRelationships(currentUserId()));
    }

    @GetMapping("/mentors/{mentorId}/learning-packages")
    public ResponseEntity<PublicLearningPackageListEnvelope> publicOfferings(@PathVariable UUID mentorId) {
        return ResponseEntity.ok(learningPackageService.getPublicOfferings(mentorId));
    }

    @PostMapping("/learning-packages/purchase")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PackagePurchaseOrderEnvelope> purchase(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreatePackagePurchaseRequest request
    ) {
        if (idempotencyKey == null || idempotencyKey.length() < 8 || idempotencyKey.length() > 128) {
            throw new BadRequestException("Idempotency-Key header must be between 8 and 128 characters");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(learningPackageService.createPurchaseOrder(currentUserId(), request, idempotencyKey));
    }

    @GetMapping("/learning-packages/my")
    public ResponseEntity<PurchasedLearningPackageListEnvelope> myPurchases() {
        return ResponseEntity.ok(learningPackageService.listMyPurchases(currentUserId()));
    }

    @GetMapping("/learning-packages/{purchaseId}")
    public ResponseEntity<PurchasedLearningPackageEnvelope> getPurchase(@PathVariable UUID purchaseId) {
        return ResponseEntity.ok(learningPackageService.getMyPurchase(currentUserId(), purchaseId));
    }

    private static UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UUID id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return id;
    }
}
