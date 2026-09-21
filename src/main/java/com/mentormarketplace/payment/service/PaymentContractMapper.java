package com.mentormarketplace.payment.service;

import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.payment.dto.contract.CommissionBreakdownData;
import com.mentormarketplace.payment.dto.contract.PaymentData;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public final class PaymentContractMapper {

    private PaymentContractMapper() {
    }

    public static PaymentData toData(Payment p) {
        int amountPaise = toPaise(p.getAmount());
        BigDecimal feePct = p.getPlatformFeePercent();
        int platformPaise = toPaise(p.getPlatformFeeAmount());
        int mentorPaise = toPaise(p.getMentorAmount());
        float takeRate = feePct == null ? 0f : feePct.floatValue();

        CommissionBreakdownData commission = new CommissionBreakdownData(takeRate, platformPaise, mentorPaise);

        UUID bookingId = p.getBooking() != null ? p.getBooking().getId() : null;
        UUID purchaseId = p.getLearningPackagePurchase() != null
                ? p.getLearningPackagePurchase().getId()
                : null;
        UUID payerId = resolvePayerUserId(p);

        return new PaymentData(
                p.getId(),
                bookingId,
                purchaseId,
                payerId,
                amountPaise,
                p.getCurrency(),
                toApiStatus(p.getStatus()),
                p.getProvider(),
                p.getPaymentReference(),
                commission,
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    public static UUID resolvePayerUserId(Payment p) {
        if (p.getBooking() != null && p.getBooking().getMentee() != null) {
            return p.getBooking().getMentee().getId();
        }
        if (p.getLearningPackagePurchase() != null && p.getLearningPackagePurchase().getMentee() != null) {
            return p.getLearningPackagePurchase().getMentee().getId();
        }
        return null;
    }

    public static String toApiStatus(PaymentStatus status) {
        if (status == null) {
            return "pending";
        }
        return switch (status) {
            case INITIATED, ORDER_CREATED, PENDING -> "pending";
            case SUCCESS, COMPLETED, PAID -> "captured";
            case FAILED, CANCELLED -> "failed";
            case REFUNDED -> "refunded";
            case PARTIALLY_REFUNDED -> "partially_refunded";
        };
    }

    public static int toPaise(BigDecimal rupees) {
        if (rupees == null) {
            return 0;
        }
        return rupees.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
