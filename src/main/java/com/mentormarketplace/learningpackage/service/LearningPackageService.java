package com.mentormarketplace.learningpackage.service;

import com.mentormarketplace.learningpackage.dto.CreatePackagePurchaseRequest;
import com.mentormarketplace.learningpackage.dto.MentorPackageOfferingListEnvelope;
import com.mentormarketplace.learningpackage.dto.PackagePurchaseOrderEnvelope;
import com.mentormarketplace.learningpackage.dto.PublicLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.UpdateMentorPackageOfferingsRequest;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import java.util.UUID;

public interface LearningPackageService {

    MentorPackageOfferingListEnvelope getMyOfferings(UUID mentorUserId);

    MentorPackageOfferingListEnvelope updateMyOfferings(UUID mentorUserId, UpdateMentorPackageOfferingsRequest request);

    PublicLearningPackageListEnvelope getPublicOfferings(UUID mentorId);

    PackagePurchaseOrderEnvelope createPurchaseOrder(
            UUID menteeUserId,
            CreatePackagePurchaseRequest request,
            String idempotencyKey
    );

    void activatePurchaseAfterPayment(PurchasedLearningPackage purchase);

    PurchasedLearningPackageListEnvelope listMyPurchases(UUID menteeUserId);

    PurchasedLearningPackageEnvelope getMyPurchase(UUID menteeUserId, UUID purchaseId);

    PurchasedLearningPackageListEnvelope listMentorRelationships(UUID mentorUserId);

    /** Atomically consume one class; returns the locked purchase. */
    PurchasedLearningPackage redeemOneClass(UUID purchaseId, UUID menteeUserId, UUID mentorId);

    void markExpiredPackages();
}
