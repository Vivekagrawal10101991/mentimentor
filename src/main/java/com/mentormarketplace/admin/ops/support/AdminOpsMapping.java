package com.mentormarketplace.admin.ops.support;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PaymentBriefDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PersonSummaryDto;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.support.UserPhoneNumbers;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;

public final class AdminOpsMapping {

    public static final Set<PaymentStatus> TERMINAL_PAID = EnumSet.of(
            PaymentStatus.PAID,
            PaymentStatus.SUCCESS,
            PaymentStatus.COMPLETED
    );

    private AdminOpsMapping() {
    }

    public static <T> PageResponse<T> page(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    public static PersonSummaryDto person(User user) {
        if (user == null) {
            return null;
        }
        return new PersonSummaryDto(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getAccountStatus() != null ? user.getAccountStatus().name() : null,
                UserPhoneNumbers.isRealPhone(user.getCountryCode()) ? user.getCountryCode() : null,
                UserPhoneNumbers.isRealPhone(user.getCountryCode()) ? user.getPhoneNumber() : null
        );
    }

    public static String displayName(User user) {
        if (user == null) {
            return null;
        }
        String first = user.getFirstName() != null ? user.getFirstName() : "";
        String last = user.getLastName() != null ? user.getLastName() : "";
        String combined = (first + " " + last).trim();
        if (!combined.isEmpty()) {
            return combined;
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail();
        }
        return user.getId() != null ? user.getId().toString() : null;
    }

    public static String displayName(Mentor mentor) {
        return mentor == null ? null : displayName(mentor.getUser());
    }

    public static String maskSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        if (sessionId.length() <= 8) {
            return "****";
        }
        return sessionId.substring(0, 4) + "…" + sessionId.substring(sessionId.length() - 4);
    }

    public static PaymentBriefDto paymentBrief(Payment payment) {
        return new PaymentBriefDto(
                payment.getId(),
                payment.getAmount(),
                payment.getPlatformFeeAmount(),
                payment.getMentorAmount(),
                payment.getStatus() != null ? payment.getStatus().name() : null,
                payment.getCurrency(),
                payment.getPaymentReference(),
                maskSessionId(payment.getPaymentSessionId()),
                payment.getConfirmedAt(),
                payment.getCreatedAt()
        );
    }

    public static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public static List<String> categories(Mentor mentor) {
        if (mentor == null || mentor.getExpertise() == null) {
            return List.of();
        }
        return mentor.getExpertise().stream()
                .map(e -> e.getCategory())
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .toList();
    }
}
