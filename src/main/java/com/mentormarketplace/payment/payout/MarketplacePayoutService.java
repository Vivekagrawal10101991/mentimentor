package com.mentormarketplace.payment.payout;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.payment.cashfree.CashfreeApiClient;
import com.mentormarketplace.payment.cashfree.CashfreeApiException;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateVendorRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeVendorResponse;
import com.mentormarketplace.payment.payout.dto.MentorPayoutProfileData;
import com.mentormarketplace.payment.payout.dto.UpsertMentorPayoutRequest;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Central abstraction for Cashfree Easy Split vendor onboarding and status.
 * Controllers must not call Cashfree vendor APIs directly.
 */
@Service
public class MarketplacePayoutService {

    private static final Logger log = LoggerFactory.getLogger(MarketplacePayoutService.class);

    private final MentorRepository mentorRepository;
    private final MentorPayoutProfileRepository payoutProfileRepository;
    private final CashfreeApiClient cashfreeApiClient;
    private final CashfreeProperties cashfreeProperties;

    public MarketplacePayoutService(
            MentorRepository mentorRepository,
            MentorPayoutProfileRepository payoutProfileRepository,
            CashfreeApiClient cashfreeApiClient,
            CashfreeProperties cashfreeProperties
    ) {
        this.mentorRepository = mentorRepository;
        this.payoutProfileRepository = payoutProfileRepository;
        this.cashfreeApiClient = cashfreeApiClient;
        this.cashfreeProperties = cashfreeProperties;
    }

    @Transactional(readOnly = true)
    public Optional<MentorPayoutProfile> findByMentorId(UUID mentorId) {
        return payoutProfileRepository.findByMentor_Id(mentorId);
    }

    @Transactional(readOnly = true)
    public MentorPayoutProfileData getMyPayoutProfile(UUID mentorUserId) {
        Mentor mentor = requireMentor(mentorUserId);
        return payoutProfileRepository.findByMentor_Id(mentor.getId())
                .map(this::toData)
                .orElseGet(() -> emptyData(mentor.getId()));
    }

    @Transactional
    public MentorPayoutProfileData upsertAndLinkVendor(UUID mentorUserId, UpsertMentorPayoutRequest request) {
        Mentor mentor = requireMentor(mentorUserId);
        validatePayoutInput(request);

        MentorPayoutProfile profile = payoutProfileRepository.findByMentor_Id(mentor.getId())
                .orElseGet(() -> {
                    MentorPayoutProfile created = new MentorPayoutProfile();
                    created.setMentor(mentor);
                    return created;
                });

        profile.setAccountHolderName(request.accountHolderName().trim());
        if (request.bankAccountNumber() != null && !request.bankAccountNumber().isBlank()) {
            String account = request.bankAccountNumber().replaceAll("\\s+", "");
            profile.setBankAccountNumber(account);
            profile.setBankAccountLast4(account.substring(Math.max(0, account.length() - 4)));
        }
        if (request.bankIfsc() != null && !request.bankIfsc().isBlank()) {
            profile.setBankIfsc(request.bankIfsc().trim().toUpperCase(Locale.ROOT));
        }
        if (request.upiVpa() != null && !request.upiVpa().isBlank()) {
            profile.setUpiVpa(request.upiVpa().trim());
        }
        if (request.pan() != null && request.pan().length() >= 4) {
            profile.setPanLast4(request.pan().substring(request.pan().length() - 4).toUpperCase(Locale.ROOT));
        }

        String vendorId = profile.getCashfreeVendorId();
        if (vendorId == null || vendorId.isBlank()) {
            vendorId = "mm_" + mentor.getId().toString().replace("-", "").substring(0, 24);
            profile.setCashfreeVendorId(vendorId);
        }

        if (!cashfreeProperties.isConfigured()) {
            profile.setVendorStatus(MentorVendorStatus.PENDING);
            profile.setFailureReason("Cashfree not configured in this environment; details saved locally");
            profile.setVendorSyncedAt(Instant.now());
            return toData(payoutProfileRepository.save(profile));
        }

        try {
            CashfreeCreateVendorRequest vendorRequest = buildVendorRequest(mentor, profile, request, vendorId);
            CashfreeVendorResponse response = cashfreeApiClient.createVendor(vendorRequest, UUID.randomUUID().toString());
            profile.setVendorStatus(mapVendorStatus(response.status()));
            profile.setFailureReason(null);
            profile.setVendorSyncedAt(Instant.now());
            log.info("Linked Cashfree vendor {} for mentor {} status={}", vendorId, mentor.getId(), profile.getVendorStatus());
        } catch (CashfreeApiException ex) {
            profile.setVendorStatus(MentorVendorStatus.FAILED);
            profile.setFailureReason("Vendor onboarding failed; verify bank details and try again");
            log.warn("Cashfree vendor create failed for mentor {}: {}", mentor.getId(), ex.getMessage());
        }

        return toData(payoutProfileRepository.save(profile));
    }

    @Transactional
    public MentorPayoutProfileData refreshVendorStatus(UUID mentorUserId) {
        Mentor mentor = requireMentor(mentorUserId);
        MentorPayoutProfile profile = payoutProfileRepository.findByMentor_Id(mentor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payout profile not found"));
        if (profile.getCashfreeVendorId() == null || !cashfreeProperties.isConfigured()) {
            return toData(profile);
        }
        try {
            CashfreeVendorResponse response = cashfreeApiClient.getVendor(profile.getCashfreeVendorId());
            profile.setVendorStatus(mapVendorStatus(response.status()));
            profile.setVendorSyncedAt(Instant.now());
            profile.setFailureReason(null);
            payoutProfileRepository.save(profile);
        } catch (CashfreeApiException ex) {
            log.warn("Failed to refresh vendor status for {}: {}", mentor.getId(), ex.getMessage());
        }
        return toData(profile);
    }

    @Transactional
    public void applyVendorStatusFromWebhook(String vendorId, String status) {
        payoutProfileRepository.findByCashfreeVendorId(vendorId).ifPresent(profile -> {
            profile.setVendorStatus(mapVendorStatus(status));
            profile.setVendorSyncedAt(Instant.now());
            payoutProfileRepository.save(profile);
        });
    }

    private CashfreeCreateVendorRequest buildVendorRequest(
            Mentor mentor,
            MentorPayoutProfile profile,
            UpsertMentorPayoutRequest request,
            String vendorId
    ) {
        User user = mentor.getUser();
        String phone = normalizePhone(user);
        String email = user.getEmail() != null && !user.getEmail().isBlank()
                ? user.getEmail()
                : vendorId + "@vendors.mentimentor.com";

        CashfreeCreateVendorRequest.Bank bank = null;
        CashfreeCreateVendorRequest.Upi upi = null;
        if (profile.getBankAccountNumber() != null && profile.getBankIfsc() != null) {
            bank = new CashfreeCreateVendorRequest.Bank(
                    profile.getBankAccountNumber(),
                    profile.getAccountHolderName(),
                    profile.getBankIfsc()
            );
        } else if (profile.getUpiVpa() != null) {
            upi = new CashfreeCreateVendorRequest.Upi(profile.getUpiVpa(), profile.getAccountHolderName());
        }

        CashfreeCreateVendorRequest.KycDetails kyc = new CashfreeCreateVendorRequest.KycDetails(
                "INDIVIDUAL",
                null,
                request.pan() != null ? request.pan().trim().toUpperCase(Locale.ROOT) : null,
                null
        );

        return new CashfreeCreateVendorRequest(
                vendorId,
                "ACTIVE",
                profile.getAccountHolderName(),
                email,
                phone,
                true,
                1,
                bank,
                upi,
                kyc
        );
    }

    private static void validatePayoutInput(UpsertMentorPayoutRequest request) {
        boolean hasBank = request.bankAccountNumber() != null && !request.bankAccountNumber().isBlank()
                && request.bankIfsc() != null && !request.bankIfsc().isBlank();
        boolean hasUpi = request.upiVpa() != null && !request.upiVpa().isBlank();
        if (!hasBank && !hasUpi) {
            throw new BadRequestException("Provide bank account + IFSC, or a UPI VPA");
        }
    }

    private static String normalizePhone(User user) {
        String digits = user.getPhoneNumber() == null ? "" : user.getPhoneNumber().replaceAll("\\D", "");
        if (digits.length() >= 10) {
            return digits.substring(digits.length() - 10);
        }
        return "9999999999";
    }

    private static MentorVendorStatus mapVendorStatus(String status) {
        if (status == null || status.isBlank()) {
            return MentorVendorStatus.PENDING;
        }
        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "ACTIVE" -> MentorVendorStatus.ACTIVE;
            case "BLOCKED", "INACTIVE" -> MentorVendorStatus.BLOCKED;
            case "IN_REVIEW", "UNDER_REVIEW", "ACTION_REQUIRED" -> MentorVendorStatus.IN_REVIEW;
            case "FAILED", "REJECTED" -> MentorVendorStatus.FAILED;
            default -> MentorVendorStatus.PENDING;
        };
    }

    private Mentor requireMentor(UUID mentorUserId) {
        return mentorRepository.findByUserId(mentorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor profile not found for user"));
    }

    private MentorPayoutProfileData toData(MentorPayoutProfile profile) {
        return new MentorPayoutProfileData(
                profile.getMentor().getId(),
                profile.getVendorStatus().name(),
                profile.getCashfreeVendorId(),
                profile.getAccountHolderName(),
                maskAccount(profile.getBankAccountLast4()),
                profile.getBankIfsc(),
                maskUpi(profile.getUpiVpa()),
                profile.getPanLast4(),
                profile.isSettlementReady(),
                profile.getFailureReason(),
                profile.getUpdatedAt()
        );
    }

    private static MentorPayoutProfileData emptyData(UUID mentorId) {
        return new MentorPayoutProfileData(
                mentorId,
                MentorVendorStatus.NOT_STARTED.name(),
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                null,
                null
        );
    }

    private static String maskAccount(String last4) {
        if (last4 == null || last4.isBlank()) {
            return null;
        }
        return "XXXX" + last4;
    }

    private static String maskUpi(String vpa) {
        if (vpa == null || vpa.isBlank()) {
            return null;
        }
        int at = vpa.indexOf('@');
        if (at <= 1) {
            return "****";
        }
        return vpa.charAt(0) + "***" + vpa.substring(at);
    }
}
