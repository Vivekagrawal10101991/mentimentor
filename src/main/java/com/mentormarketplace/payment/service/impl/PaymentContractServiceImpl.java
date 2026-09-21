package com.mentormarketplace.payment.service.impl;

import com.mentormarketplace.booking.IdempotencyService;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.learningpackage.repository.PurchasedLearningPackageRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.payment.cashfree.CashfreeApiClient;
import com.mentormarketplace.payment.cashfree.CashfreeApiException;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateRefundRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeRefundResponse;
import com.mentormarketplace.payment.dto.contract.CreateRefundRequest;
import com.mentormarketplace.payment.dto.contract.ListPaymentsEnvelope;
import com.mentormarketplace.payment.dto.contract.PaginationData;
import com.mentormarketplace.payment.dto.contract.PaymentEnvelope;
import com.mentormarketplace.payment.dto.contract.RefundData;
import com.mentormarketplace.payment.dto.contract.RefundEnvelope;
import com.mentormarketplace.payment.model.Refund;
import com.mentormarketplace.payment.model.RefundStatus;
import com.mentormarketplace.payment.repository.RefundRepository;
import com.mentormarketplace.payment.service.PaymentContractMapper;
import com.mentormarketplace.payment.service.PaymentContractService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentContractServiceImpl implements PaymentContractService {

    private static final Logger log = LoggerFactory.getLogger(PaymentContractServiceImpl.class);

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final IdempotencyService idempotencyService;
    private final CashfreeProperties cashfreeProperties;
    private final CashfreeApiClient cashfreeApiClient;
    private final PurchasedLearningPackageRepository purchaseRepository;
    private final MentorRepository mentorRepository;

    public PaymentContractServiceImpl(
            PaymentRepository paymentRepository,
            RefundRepository refundRepository,
            IdempotencyService idempotencyService,
            CashfreeProperties cashfreeProperties,
            CashfreeApiClient cashfreeApiClient,
            PurchasedLearningPackageRepository purchaseRepository,
            MentorRepository mentorRepository
    ) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.idempotencyService = idempotencyService;
        this.cashfreeProperties = cashfreeProperties;
        this.cashfreeApiClient = cashfreeApiClient;
        this.purchaseRepository = purchaseRepository;
        this.mentorRepository = mentorRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ListPaymentsEnvelope listPayments(UUID payerUserId, int page, int pageSize) {
        Page<Payment> result = paymentRepository.findByBookingMenteeId(
                payerUserId,
                PageRequest.of(page - 1, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        List<com.mentormarketplace.payment.dto.contract.PaymentData> rows =
                result.getContent().stream().map(PaymentContractMapper::toData).toList();
        PaginationData pagination = new PaginationData(
                page,
                pageSize,
                result.getTotalElements(),
                result.getTotalPages()
        );
        return new ListPaymentsEnvelope(rows, pagination);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentEnvelope getPayment(UUID paymentId, UUID userId) {
        Payment p = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        UUID payerId = PaymentContractMapper.resolvePayerUserId(p);
        if (!Objects.equals(payerId, userId)) {
            throw new ResourceNotFoundException("Payment not found: " + paymentId);
        }
        return new PaymentEnvelope(PaymentContractMapper.toData(p));
    }

    @Override
    @Transactional
    public RefundEnvelope createRefund(UUID paymentId, UUID userId, CreateRefundRequest request, String idempotencyKey) {
        Optional<UUID> existingRefund = idempotencyService.getExistingRefundId(idempotencyKey);
        if (existingRefund.isPresent()) {
            Refund r = refundRepository.findById(existingRefund.get())
                    .orElseThrow(() -> new ResourceNotFoundException("Refund not found: " + existingRefund.get()));
            return new RefundEnvelope(toRefundData(r));
        }

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        UUID payerId = PaymentContractMapper.resolvePayerUserId(payment);
        if (!Objects.equals(payerId, userId)) {
            throw new ResourceNotFoundException("Payment not found: " + paymentId);
        }
        if (!payment.getStatus().isTerminalPaid()) {
            throw new BadRequestException("Only paid payments can be refunded");
        }

        PackageRefundPlan packagePlan = null;
        if (payment.isPackagePurchasePayment()) {
            packagePlan = planPackageRefund(payment);
        }

        int maxPaise = PaymentContractMapper.toPaise(payment.getAmount());
        int refundPaise = request.amount();
        if (packagePlan != null) {
            refundPaise = Math.min(refundPaise, packagePlan.refundPaise());
        }
        if (refundPaise <= 0 || refundPaise > maxPaise) {
            throw new BadRequestException("Refund amount is invalid");
        }

        BigDecimal refundRupees = BigDecimal.valueOf(refundPaise)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);

        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(refundPaise);
        refund.setCurrency(payment.getCurrency());
        refund.setReason(request.reason());
        refund.setStatus(RefundStatus.pending);

        if (cashfreeProperties.isConfigured() && payment.getProviderOrderId() != null) {
            try {
                String refundId = "rf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
                CashfreeRefundResponse response = cashfreeApiClient.createRefund(
                        payment.getProviderOrderId(),
                        new CashfreeCreateRefundRequest(refundId, refundRupees, request.reason(), "STANDARD"),
                        idempotencyKey
                );
                String status = response.refundStatus() == null ? "" : response.refundStatus().toUpperCase();
                if ("SUCCESS".equals(status) || "PENDING".equals(status) || "ONHOLD".equals(status)) {
                    refund.setStatus("SUCCESS".equals(status) ? RefundStatus.succeeded : RefundStatus.pending);
                } else {
                    refund.setStatus(RefundStatus.failed);
                }
            } catch (CashfreeApiException ex) {
                log.warn("Cashfree refund failed for payment {}: {}", paymentId, ex.getMessage());
                refund.setStatus(RefundStatus.failed);
            }
        } else {
            // Local/dev without Cashfree: mark succeeded and adjust local ledgers.
            refund.setStatus(RefundStatus.succeeded);
        }

        if (refund.getStatus() == RefundStatus.succeeded) {
            applyLocalRefundEffects(payment, refundRupees, refundPaise, maxPaise, packagePlan);
        }

        Refund saved = refundRepository.save(refund);
        idempotencyService.rememberRefund(idempotencyKey, saved.getId());
        return new RefundEnvelope(toRefundData(saved));
    }

    private void applyLocalRefundEffects(
            Payment payment,
            BigDecimal refundRupees,
            int refundPaise,
            int maxPaise,
            PackageRefundPlan packagePlan
    ) {
        if (payment.isSplitApplied()) {
            // Easy Split vendor adjustment is handled by Cashfree refund settlement;
            // do not double-debit internal wallet when split was applied at order time.
        } else {
            Mentor mentor = resolveMentor(payment);
            BigDecimal wallet = mentor.getWalletBalance() == null ? BigDecimal.ZERO : mentor.getWalletBalance();
            BigDecimal debit = refundRupees.min(payment.getMentorAmount());
            if (packagePlan != null) {
                debit = packagePlan.mentorDebit();
            }
            mentor.setWalletBalance(wallet.subtract(debit).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
            mentorRepository.save(mentor);
        }

        if (refundPaise >= maxPaise) {
            payment.setStatus(PaymentStatus.REFUNDED);
        } else {
            payment.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
        }
        paymentRepository.save(payment);

        if (packagePlan != null && packagePlan.cancelPackage()) {
            PurchasedLearningPackage purchase = payment.getLearningPackagePurchase();
            purchase.setStatus(LearningPackageStatus.REFUNDED);
            purchase.setRemainingClassCount(0);
            purchaseRepository.save(purchase);
        }
    }

    /**
     * Unused-class refunds use the original purchase snapshot (never today's mentor rate).
     * Partially used packages: refund remaining classes × (learnerPaid / purchasedClassCount).
     */
    private PackageRefundPlan planPackageRefund(Payment payment) {
        PurchasedLearningPackage purchase = payment.getLearningPackagePurchase();
        if (purchase == null) {
            throw new BadRequestException("Package purchase missing for payment");
        }
        int purchased = purchase.getPurchasedClassCount();
        int remaining = purchase.getRemainingClassCount();
        if (purchased <= 0) {
            throw new BadRequestException("Invalid package class count");
        }
        if (remaining <= 0) {
            throw new BadRequestException("No unused classes remain to refund");
        }

        BigDecimal perClassLearner = purchase.getLearnerPaidAmount()
                .divide(BigDecimal.valueOf(purchased), 4, RoundingMode.HALF_UP);
        BigDecimal perClassMentor = purchase.getMentorPayoutAmount()
                .divide(BigDecimal.valueOf(purchased), 4, RoundingMode.HALF_UP);
        BigDecimal refundRupees = perClassLearner.multiply(BigDecimal.valueOf(remaining)).setScale(0, RoundingMode.HALF_UP);
        BigDecimal mentorDebit = perClassMentor.multiply(BigDecimal.valueOf(remaining)).setScale(0, RoundingMode.HALF_UP);
        int refundPaise = PaymentContractMapper.toPaise(refundRupees);
        boolean cancel = remaining == purchased;
        return new PackageRefundPlan(refundPaise, mentorDebit, cancel);
    }

    private Mentor resolveMentor(Payment payment) {
        if (payment.getBooking() != null) {
            return payment.getBooking().getMentor();
        }
        if (payment.getLearningPackagePurchase() != null) {
            return payment.getLearningPackagePurchase().getMentor();
        }
        throw new BadRequestException("Payment is not linked to a mentor");
    }

    private static RefundData toRefundData(Refund r) {
        return new RefundData(
                r.getId(),
                r.getPayment().getId(),
                r.getAmount(),
                r.getCurrency(),
                r.getReason(),
                r.getStatus().name(),
                r.getCreatedAt()
        );
    }

    private record PackageRefundPlan(int refundPaise, BigDecimal mentorDebit, boolean cancelPackage) {
    }
}
