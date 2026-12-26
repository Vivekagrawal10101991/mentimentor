package com.mentormarketplace.auth.service;

import com.mentormarketplace.auth.dto.OtpVerifyResult;
import com.mentormarketplace.auth.dto.SendOtpRequest;
import com.mentormarketplace.auth.dto.SendOtpResponse;
import com.mentormarketplace.auth.dto.VerifyOtpRequest;
import java.util.UUID;

public interface OtpAuthService {

    SendOtpResponse sendOtp(SendOtpRequest request);

    OtpVerifyResult verifyOtp(VerifyOtpRequest request);

    /** Checks a sign-in code without creating or signing in a student or mentor account. */
    VerifiedPhone verifyPhone(VerifyOtpRequest request);

    /** Sends a code to a parent's phone, which the parent passes on to their child. */
    SendOtpResponse sendParentLinkOtp(UUID studentId, String countryCode, String phoneNumber);

    /** Accepts only a code sent for this student. */
    VerifiedPhone verifyParentLinkOtp(UUID studentId, VerifyOtpRequest request);

    record VerifiedPhone(String countryCode, String phoneNumber) {}
}

