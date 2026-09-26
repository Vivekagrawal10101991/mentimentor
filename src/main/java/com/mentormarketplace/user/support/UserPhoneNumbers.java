package com.mentormarketplace.user.support;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.util.UUID;

/** Shared helpers for validating and assigning real phone numbers on {@link User}. */
public final class UserPhoneNumbers {

    /** Reserved prefix used for Google-only accounts that have not linked a real phone. */
    public static final String SYNTHETIC_COUNTRY_CODE = "+999";

    private UserPhoneNumbers() {
    }

    public static boolean isRealPhone(String countryCode) {
        return countryCode != null
                && !countryCode.isBlank()
                && !SYNTHETIC_COUNTRY_CODE.equals(countryCode.trim());
    }

    /**
     * Validates and assigns {@code countryCode} + {@code phoneNumber} on {@code user},
     * rejecting duplicates owned by another account.
     */
    public static void apply(
            User user,
            String countryCode,
            String phoneNumber,
            UserRepository userRepository
    ) {
        if (countryCode == null || countryCode.isBlank()) {
            throw new BadRequestException("countryCode is required");
        }
        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new BadRequestException("phoneNumber is required");
        }
        String cc = countryCode.trim();
        String phone = phoneNumber.trim().replaceAll("\\D", "");
        if (!cc.matches("^\\+[1-9][0-9]{0,3}$")) {
            throw new BadRequestException("countryCode must be in +<1-3 digits> format");
        }
        if (!phone.matches("^[0-9]{6,15}$")) {
            throw new BadRequestException("phoneNumber must be 6-15 digits");
        }
        UUID selfId = user.getId();
        userRepository.findByCountryCodeAndPhoneNumber(cc, phone).ifPresent(existing -> {
            if (selfId == null || !existing.getId().equals(selfId)) {
                throw new BadRequestException("This phone number is already registered");
            }
        });
        user.setCountryCode(cc);
        user.setPhoneNumber(phone);
    }

    public static String formatDisplay(String countryCode, String phoneNumber) {
        if (!isRealPhone(countryCode)) {
            return null;
        }
        if (phoneNumber == null || phoneNumber.isBlank()) {
            return null;
        }
        return (countryCode.trim() + " " + phoneNumber.trim()).trim();
    }
}
