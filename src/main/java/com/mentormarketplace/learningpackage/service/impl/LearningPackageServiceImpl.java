package com.mentormarketplace.learningpackage.service.impl;

import com.mentormarketplace.booking.IdempotencyService;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.learningpackage.dto.CreatePackagePurchaseRequest;
import com.mentormarketplace.learningpackage.dto.MentorPackageOfferingData;
import com.mentormarketplace.learningpackage.dto.MentorPackageOfferingListEnvelope;
import com.mentormarketplace.learningpackage.dto.PackagePurchaseOrderData;
import com.mentormarketplace.learningpackage.dto.PackagePurchaseOrderEnvelope;
import com.mentormarketplace.learningpackage.dto.PublicLearningPackageData;
import com.mentormarketplace.learningpackage.dto.PublicLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageData;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageEnvelope;
import com.mentormarketplace.learningpackage.dto.PurchasedLearningPackageListEnvelope;
import com.mentormarketplace.learningpackage.dto.UpdateMentorPackageOfferingsRequest;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.LearningPackageType;
import com.mentormarketplace.learningpackage.model.MentorPackageOffering;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.learningpackage.repository.MentorPackageOfferingRepository;
import com.mentormarketplace.learningpackage.repository.PurchasedLearningPackageRepository;
import com.mentormarketplace.learningpackage.service.LearningPackageService;
import com.mentormarketplace.learningpackage.service.PackagePricingQuote;
import com.mentormarketplace.learningpackage.service.PackagePricingService;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LearningPackageServiceImpl implements LearningPackageService {

    private final MentorRepository mentorRepository;
    private final UserRepository userRepository;
    private final MentorPackageOfferingRepository offeringRepository;
    private final PurchasedLearningPackageRepository purchaseRepository;
    private final PaymentRepository paymentRepository;
    private final PackagePricingService pricingService;
    private final IdempotencyService idempotencyService;

    public LearningPackageServiceImpl(
            MentorRepository mentorRepository,
            UserRepository userRepository,
            MentorPackageOfferingRepository offeringRepository,
            PurchasedLearningPackageRepository purchaseRepository,
            PaymentRepository paymentRepository,
            PackagePricingService pricingService,
            IdempotencyService idempotencyService
    ) {
        this.mentorRepository = mentorRepository;
        this.userRepository = userRepository;
        this.offeringRepository = offeringRepository;
        this.purchaseRepository = purchaseRepository;
        this.paymentRepository = paymentRepository;
        this.pricingService = pricingService;
        this.idempotencyService = idempotencyService;
    }

    @Override
    @Transactional
    public MentorPackageOfferingListEnvelope getMyOfferings(UUID mentorUserId) {
        Mentor mentor = requireMentorByUserId(mentorUserId);
        ensureDefaultOfferings(mentor);
        return new MentorPackageOfferingListEnvelope(buildMentorOfferingData(mentor));
    }

    @Override
    @Transactional
    public MentorPackageOfferingListEnvelope updateMyOfferings(
            UUID mentorUserId,
            UpdateMentorPackageOfferingsRequest request
    ) {
        Mentor mentor = requireMentorByUserId(mentorUserId);
        ensureDefaultOfferings(mentor);

        for (UpdateMentorPackageOfferingsRequest.PackageOfferingToggle toggle : request.offerings()) {
            LearningPackageType type = parseType(toggle.packageType());
            MentorPackageOffering offering = offeringRepository
                    .findByMentor_IdAndPackageType(mentor.getId(), type)
                    .orElseGet(() -> {
                        MentorPackageOffering created = new MentorPackageOffering();
                        created.setMentor(mentor);
                        created.setPackageType(type);
                        return created;
                    });
            offering.setEnabled(Boolean.TRUE.equals(toggle.enabled()));
            offeringRepository.save(offering);
        }
        return new MentorPackageOfferingListEnvelope(buildMentorOfferingData(mentor));
    }

    @Override
    @Transactional(readOnly = true)
    public PublicLearningPackageListEnvelope getPublicOfferings(UUID mentorId) {
        Mentor mentor = mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found: " + mentorId));
        BigDecimal rate;
        try {
            rate = currentBaseRate(mentor);
        } catch (BadRequestException ex) {
            // Mentor profile not rate-ready yet — show no packages rather than failing the page.
            return new PublicLearningPackageListEnvelope(List.of());
        }

        List<MentorPackageOffering> offerings =
                offeringRepository.findByMentor_IdOrderByPackageTypeAsc(mentor.getId());

        List<PublicLearningPackageData> data = new ArrayList<>();
        if (offerings.isEmpty()) {
            // No mentor preferences yet → all platform packages are available by default.
            for (LearningPackageType type : LearningPackageType.values()) {
                data.add(toPublicData(pricingService.quote(rate, type)));
            }
        } else {
            for (MentorPackageOffering offering : offerings) {
                if (!offering.isEnabled()) {
                    continue;
                }
                data.add(toPublicData(pricingService.quote(rate, offering.getPackageType())));
            }
        }
        data.sort((a, b) -> Integer.compare(a.classCount(), b.classCount()));
        return new PublicLearningPackageListEnvelope(data);
    }

    @Override
    @Transactional
    public PackagePurchaseOrderEnvelope createPurchaseOrder(
            UUID menteeUserId,
            CreatePackagePurchaseRequest request,
            String idempotencyKey
    ) {
        Optional<UUID> existingPaymentId = idempotencyService.getExistingPaymentId(idempotencyKey);
        if (existingPaymentId.isPresent()) {
            Payment existing = paymentRepository.findById(existingPaymentId.get())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
            PurchasedLearningPackage purchase = existing.getLearningPackagePurchase();
            if (purchase == null) {
                throw new BadRequestException("Idempotency key is not associated with a package purchase");
            }
            return new PackagePurchaseOrderEnvelope(toOrderData(purchase, existing));
        }

        User mentee = userRepository.findById(menteeUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + menteeUserId));
        Mentor mentor = mentorRepository.findById(request.mentorId())
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found: " + request.mentorId()));
        if (Objects.equals(mentor.getUser().getId(), menteeUserId)) {
            throw new BadRequestException("You cannot purchase a package from yourself");
        }

        LearningPackageType type = parseType(request.packageType());
        ensureDefaultOfferings(mentor);
        MentorPackageOffering offering = offeringRepository
                .findByMentor_IdAndPackageType(mentor.getId(), type)
                .orElseThrow(() -> new BadRequestException("Package is not offered by this mentor"));
        if (!offering.isEnabled()) {
            throw new BadRequestException("This package is not currently available from this mentor");
        }

        PackagePricingQuote quote = pricingService.quote(currentBaseRate(mentor), type);
        Instant now = Instant.now();

        PurchasedLearningPackage purchase = new PurchasedLearningPackage();
        purchase.setMentor(mentor);
        purchase.setMentee(mentee);
        purchase.setPackageType(type);
        purchase.setPurchasedClassCount(quote.classCount());
        purchase.setRemainingClassCount(quote.classCount());
        purchase.setBaseHourlyRateSnapshot(quote.baseHourlyRate());
        purchase.setBasePackageValue(quote.basePackageValue());
        purchase.setDiscountPercentSnapshot(quote.discountPercent());
        purchase.setDiscountAmount(quote.discountAmount());
        purchase.setLearnerPaidAmount(quote.learnerPaidAmount());
        purchase.setPlatformCommissionPercentSnapshot(quote.platformCommissionPercent());
        purchase.setPlatformCommissionAmount(quote.platformCommissionAmount());
        purchase.setMentorPayoutAmount(quote.mentorPayoutAmount());
        purchase.setStatus(LearningPackageStatus.PENDING_PAYMENT);
        purchase.setExpiresAt(now.plus(quote.validityDays(), ChronoUnit.DAYS));
        purchase = purchaseRepository.save(purchase);

        Payment payment = new Payment();
        payment.setBooking(null);
        payment.setLearningPackagePurchase(purchase);
        payment.setAmount(quote.learnerPaidAmount());
        payment.setCurrency("INR");
        payment.setPlatformFeePercent(quote.platformCommissionPercent());
        payment.setPlatformFeeAmount(quote.platformCommissionAmount());
        payment.setMentorAmount(quote.mentorPayoutAmount());
        payment.setStatus(PaymentStatus.INITIATED);
        payment.setProvider("cashfree");
        payment.setPaymentReference("pkgpay_" + purchase.getId().toString().replace("-", ""));
        payment = paymentRepository.save(payment);

        idempotencyService.rememberPayment(idempotencyKey, payment.getId());
        return new PackagePurchaseOrderEnvelope(toOrderData(purchase, payment));
    }

    @Override
    @Transactional
    public void activatePurchaseAfterPayment(PurchasedLearningPackage purchase) {
        if (purchase.getStatus() == LearningPackageStatus.ACTIVE
                || purchase.getStatus() == LearningPackageStatus.EXHAUSTED
                || purchase.getStatus() == LearningPackageStatus.EXPIRED) {
            return;
        }
        if (purchase.getStatus() != LearningPackageStatus.PENDING_PAYMENT) {
            throw new BadRequestException("Package purchase cannot be activated from status: " + purchase.getStatus());
        }
        Instant now = Instant.now();
        purchase.setStatus(LearningPackageStatus.ACTIVE);
        purchase.setPurchasedAt(now);
        // Lock expiry from purchase confirmation, using the already-snapshotted validity window length
        // (expiresAt was set at order creation from then-current validity days).
        if (purchase.getExpiresAt() == null) {
            purchase.setExpiresAt(now.plus(purchase.getPackageType().validityDays(), ChronoUnit.DAYS));
        }
        purchaseRepository.save(purchase);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchasedLearningPackageListEnvelope listMyPurchases(UUID menteeUserId) {
        List<PurchasedLearningPackageData> data = purchaseRepository
                .findByMentee_IdOrderByCreatedAtDesc(menteeUserId)
                .stream()
                .map(p -> toPurchaseData(p, false))
                .toList();
        return new PurchasedLearningPackageListEnvelope(data);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchasedLearningPackageEnvelope getMyPurchase(UUID menteeUserId, UUID purchaseId) {
        PurchasedLearningPackage purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + purchaseId));
        if (!Objects.equals(purchase.getMentee().getId(), menteeUserId)
                && !Objects.equals(purchase.getMentor().getUser().getId(), menteeUserId)) {
            throw new ResourceNotFoundException("Package not found: " + purchaseId);
        }
        boolean mentorView = Objects.equals(purchase.getMentor().getUser().getId(), menteeUserId);
        return new PurchasedLearningPackageEnvelope(toPurchaseData(purchase, mentorView));
    }

    @Override
    @Transactional(readOnly = true)
    public PurchasedLearningPackageListEnvelope listMentorRelationships(UUID mentorUserId) {
        Mentor mentor = requireMentorByUserId(mentorUserId);
        List<PurchasedLearningPackageData> data = purchaseRepository
                .findByMentor_IdOrderByCreatedAtDesc(mentor.getId())
                .stream()
                .filter(p -> p.getStatus() != LearningPackageStatus.PENDING_PAYMENT
                        && p.getStatus() != LearningPackageStatus.CANCELLED)
                .map(p -> toPurchaseData(p, true))
                .toList();
        return new PurchasedLearningPackageListEnvelope(data);
    }

    @Override
    @Transactional
    public PurchasedLearningPackage redeemOneClass(UUID purchaseId, UUID menteeUserId, UUID mentorId) {
        markExpiredPackages();
        PurchasedLearningPackage purchase = purchaseRepository.findByIdForUpdate(purchaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + purchaseId));

        if (!Objects.equals(purchase.getMentee().getId(), menteeUserId)) {
            throw new BadRequestException("Package does not belong to this learner");
        }
        if (!Objects.equals(purchase.getMentor().getId(), mentorId)) {
            throw new BadRequestException("Package does not belong to this mentor");
        }
        if (purchase.getStatus() == LearningPackageStatus.EXPIRED
                || (purchase.getExpiresAt() != null && purchase.getExpiresAt().isBefore(Instant.now()))) {
            purchase.setStatus(LearningPackageStatus.EXPIRED);
            purchaseRepository.save(purchase);
            throw new BadRequestException("This package has expired");
        }
        if (purchase.getStatus() != LearningPackageStatus.ACTIVE) {
            throw new BadRequestException("Package is not active; status=" + purchase.getStatus());
        }
        if (purchase.getRemainingClassCount() <= 0) {
            purchase.setStatus(LearningPackageStatus.EXHAUSTED);
            purchaseRepository.save(purchase);
            throw new BadRequestException("No remaining classes in this package");
        }

        int remaining = purchase.getRemainingClassCount() - 1;
        purchase.setRemainingClassCount(remaining);
        if (remaining == 0) {
            purchase.setStatus(LearningPackageStatus.EXHAUSTED);
        }
        return purchaseRepository.save(purchase);
    }

    @Override
    @Transactional
    public void markExpiredPackages() {
        Instant now = Instant.now();
        for (PurchasedLearningPackage purchase : purchaseRepository.findExpiredActive(now)) {
            purchase.setStatus(LearningPackageStatus.EXPIRED);
            purchaseRepository.save(purchase);
        }
    }

    private void ensureDefaultOfferings(Mentor mentor) {
        Map<LearningPackageType, MentorPackageOffering> existing = new EnumMap<>(LearningPackageType.class);
        for (MentorPackageOffering offering : offeringRepository.findByMentor_IdOrderByPackageTypeAsc(mentor.getId())) {
            existing.put(offering.getPackageType(), offering);
        }
        for (LearningPackageType type : LearningPackageType.values()) {
            if (!existing.containsKey(type)) {
                MentorPackageOffering offering = new MentorPackageOffering();
                offering.setMentor(mentor);
                offering.setPackageType(type);
                offering.setEnabled(true);
                offeringRepository.save(offering);
            }
        }
    }

    private List<MentorPackageOfferingData> buildMentorOfferingData(Mentor mentor) {
        BigDecimal rate = currentBaseRate(mentor);
        Map<LearningPackageType, MentorPackageOffering> byType = new EnumMap<>(LearningPackageType.class);
        for (MentorPackageOffering offering : offeringRepository.findByMentor_IdOrderByPackageTypeAsc(mentor.getId())) {
            byType.put(offering.getPackageType(), offering);
        }
        List<MentorPackageOfferingData> data = new ArrayList<>();
        for (LearningPackageType type : LearningPackageType.values()) {
            MentorPackageOffering offering = byType.get(type);
            boolean enabled = offering == null || offering.isEnabled();
            PackagePricingQuote quote = pricingService.quote(rate, type);
            data.add(new MentorPackageOfferingData(
                    type.name(),
                    type.displayName(),
                    quote.classCount(),
                    type.discountPercent(),
                    enabled,
                    quote.baseHourlyRate(),
                    quote.basePackageValue(),
                    quote.learnerPaidAmount(),
                    quote.learnerPricePerClass(),
                    quote.platformCommissionAmount(),
                    quote.mentorPayoutAmount(),
                    quote.mentorPayoutPerClass(),
                    quote.savingsAmount(),
                    quote.validityDays()
            ));
        }
        return data;
    }

    private static BigDecimal currentBaseRate(Mentor mentor) {
        if (mentor.getHourlyRate() != null && mentor.getHourlyRate().compareTo(BigDecimal.ZERO) > 0) {
            return mentor.getHourlyRate();
        }
        if (mentor.getRecommendedHourlyRate() != null
                && mentor.getRecommendedHourlyRate().compareTo(BigDecimal.ZERO) > 0) {
            return mentor.getRecommendedHourlyRate();
        }
        throw new BadRequestException("Mentor does not have a session rate yet");
    }

    private Mentor requireMentorByUserId(UUID mentorUserId) {
        return mentorRepository.findByUserId(mentorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor profile not found for user"));
    }

    private static LearningPackageType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("packageType is required");
        }
        try {
            return LearningPackageType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(
                    "Invalid packageType. Allowed: " + Arrays.toString(LearningPackageType.values())
            );
        }
    }

    private static PublicLearningPackageData toPublicData(PackagePricingQuote quote) {
        LearningPackageType type = quote.packageType();
        return new PublicLearningPackageData(
                type.name(),
                type.displayName(),
                type.learnerLabel(),
                quote.classCount(),
                type.discountPercent(),
                quote.learnerPaidAmount(),
                quote.learnerPricePerClass(),
                quote.savingsAmount(),
                quote.validityDays(),
                "INR"
        );
    }

    private PackagePurchaseOrderData toOrderData(PurchasedLearningPackage purchase, Payment payment) {
        return new PackagePurchaseOrderData(
                purchase.getId(),
                payment.getId(),
                payment.getPaymentReference(),
                purchase.getMentor().getId(),
                purchase.getPackageType().name(),
                purchase.getPackageType().displayName(),
                purchase.getPurchasedClassCount(),
                purchase.getLearnerPaidAmount(),
                purchase.getDiscountAmount(),
                purchase.getPackageType().validityDays(),
                purchase.getStatus().name(),
                purchase.getExpiresAt(),
                payment.getCurrency()
        );
    }

    private PurchasedLearningPackageData toPurchaseData(PurchasedLearningPackage purchase, boolean mentorView) {
        User mentee = purchase.getMentee();
        User mentorUser = purchase.getMentor().getUser();
        return new PurchasedLearningPackageData(
                purchase.getId(),
                purchase.getMentor().getId(),
                displayName(mentorUser),
                mentee.getId(),
                displayName(mentee),
                purchase.getPackageType().name(),
                purchase.getPackageType().displayName(),
                purchase.getPurchasedClassCount(),
                purchase.getRemainingClassCount(),
                purchase.completedClassCount(),
                purchase.getStatus().name(),
                purchase.getPurchasedAt(),
                purchase.getExpiresAt(),
                purchase.getLearnerPaidAmount(),
                purchase.getDiscountAmount(),
                mentorView ? purchase.getMentorPayoutAmount() : null,
                mentorView ? purchase.getBaseHourlyRateSnapshot() : null
        );
    }

    private static String displayName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
        String last = user.getLastName() == null ? "" : user.getLastName().trim();
        String combined = (first + " " + last).trim();
        return combined.isEmpty() ? "Learner" : combined;
    }
}
