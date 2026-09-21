package com.mentormarketplace.payment.controller;

import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.payment.dto.PaymentReconciliationData;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/payments")
public class AdminPaymentReconciliationController {

    private final PaymentRepository paymentRepository;

    public AdminPaymentReconciliationController(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @GetMapping("/{paymentId}/reconciliation")
    public ResponseEntity<PaymentReconciliationData> reconcile(@PathVariable UUID paymentId) {
        Payment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        UUID bookingId = p.getBooking() == null ? null : p.getBooking().getId();
        UUID purchaseId = p.getLearningPackagePurchase() == null ? null : p.getLearningPackagePurchase().getId();
        UUID mentorId = null;
        UUID learnerId = null;
        if (p.getBooking() != null) {
            mentorId = p.getBooking().getMentor().getId();
            learnerId = p.getBooking().getMentee().getId();
        } else if (p.getLearningPackagePurchase() != null) {
            mentorId = p.getLearningPackagePurchase().getMentor().getId();
            learnerId = p.getLearningPackagePurchase().getMentee().getId();
        }

        return ResponseEntity.ok(new PaymentReconciliationData(
                p.getId(),
                p.getPaymentReference(),
                p.getStatus().name(),
                p.getProvider(),
                p.getProviderOrderId(),
                p.getProviderCfOrderId(),
                p.getProviderPaymentId(),
                p.getPaymentSessionId() == null ? "absent" : "present",
                p.getAmount(),
                p.getPlatformFeeAmount(),
                p.getMentorAmount(),
                p.getCurrency(),
                p.isSplitApplied(),
                p.getCashfreeVendorId(),
                bookingId,
                purchaseId,
                mentorId,
                learnerId,
                p.getCreatedAt(),
                p.getConfirmedAt(),
                p.getFailureReason()
        ));
    }
}
