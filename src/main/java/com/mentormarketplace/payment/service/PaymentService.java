package com.mentormarketplace.payment.service;

import com.mentormarketplace.payment.dto.PaymentConfirmRequest;
import com.mentormarketplace.payment.dto.PaymentConfirmResponse;
import com.mentormarketplace.payment.dto.PaymentInitiateRequest;
import com.mentormarketplace.payment.dto.PaymentInitiateResponse;
import java.util.UUID;

public interface PaymentService {

    PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request, UUID callerUserId);

    PaymentConfirmResponse confirmPayment(PaymentConfirmRequest request, UUID callerUserId);
}
