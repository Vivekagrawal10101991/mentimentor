package com.mentormarketplace.payment.service;

import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.payment.cashfree.CashfreeApiClient;
import com.mentormarketplace.payment.cashfree.CashfreeApiException;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.cashfree.dto.CashfreeCreateOrderRequest;
import com.mentormarketplace.payment.cashfree.dto.CashfreeOrderResponse;
import com.mentormarketplace.payment.dto.CheckoutSessionResponse;
import com.mentormarketplace.payment.dto.PaymentVerifyResponse;
import com.mentormarketplace.payment.payout.MarketplacePayoutService;
import com.mentormarketplace.payment.payout.MentorPayoutProfile;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Creates Cashfree checkout sessions with Easy Split amounts calculated solely on the backend.
 */
@Service
public class CashfreeCheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CashfreeCheckoutService.class);

    private final PaymentRepository paymentRepository;
    private final CashfreeApiClient cashfreeApiClient;
    private final CashfreeProperties cashfreeProperties;
    private final MarketplacePayoutService marketplacePayoutService;
    private final PaymentFulfillmentService paymentFulfillmentService;

    public CashfreeCheckoutService(
            PaymentRepository paymentRepository,
            CashfreeApiClient cashfreeApiClient,
            CashfreeProperties cashfreeProperties,
            MarketplacePayoutService marketplacePayoutService,
            PaymentFulfillmentService paymentFulfillmentService
    ) {
        this.paymentRepository = paymentRepository;
        this.cashfreeApiClient = cashfreeApiClient;
        this.cashfreeProperties = cashfreeProperties;
        this.marketplacePayoutService = marketplacePayoutService;
        this.paymentFulfillmentService = paymentFulfillmentService;
    }

    @Transactional
    public CheckoutSessionResponse createCheckoutSession(UUID paymentId, UUID requesterUserId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        assertPayer(payment, requesterUserId);

        if (payment.getStatus().isTerminalPaid()) {
            throw new BadRequestException("Payment is already completed");
        }
        if (!payment.getStatus().canStartCheckout() && payment.getStatus() != PaymentStatus.CANCELLED) {
            throw new BadRequestException("Payment cannot start checkout in status " + payment.getStatus());
        }

        if (!cashfreeProperties.isConfigured()) {
            return new CheckoutSessionResponse(
                    payment.getId(),
                    payment.getPaymentReference(),
                    payment.getProviderOrderId(),
                    null,
                    payment.getAmount(),
                    payment.getCurrency(),
                    payment.getStatus().name(),
                    cashfreeProperties.frontendMode(),
                    false,
                    cashfreeProperties.returnUrl()
            );
        }

        if (payment.getPaymentSessionId() != null
                && payment.getProviderOrderId() != null
                && (payment.getStatus() == PaymentStatus.ORDER_CREATED || payment.getStatus() == PaymentStatus.PENDING)) {
            return toCheckoutResponse(payment);
        }

        return createCashfreeOrder(payment);
    }

    private CheckoutSessionResponse createCashfreeOrder(Payment payment) {
        User payer = resolvePayer(payment);
        MentorPayoutProfile payout = resolvePayoutProfile(payment).orElse(null);

        List<CashfreeCreateOrderRequest.VendorSplit> splits = null;
        boolean splitApplied = false;
        String vendorId = null;
        if (payout != null && payout.isSettlementReady()) {
            vendorId = payout.getCashfreeVendorId();
            splits = List.of(CashfreeCreateOrderRequest.VendorSplit.amountSplit(vendorId, payment.getMentorAmount()));
            splitApplied = true;
        }

        String returnUrl = UriComponentsBuilder
                .fromUriString(cashfreeProperties.returnUrl())
                .queryParam("payment_id", payment.getId().toString())
                .queryParam("order_id", "{order_id}")
                .build()
                .toUriString();

        CashfreeCreateOrderRequest request = new CashfreeCreateOrderRequest(
                payment.getPaymentReference(),
                payment.getAmount(),
                payment.getCurrency() == null ? "INR" : payment.getCurrency(),
                buildOrderNote(payment),
                new CashfreeCreateOrderRequest.CustomerDetails(
                        payer.getId().toString().replace("-", "").substring(0, 32),
                        customerPhone(payer),
                        customerEmail(payer),
                        customerName(payer)
                ),
                new CashfreeCreateOrderRequest.OrderMeta(returnUrl, null),
                splits
        );

        try {
            CashfreeOrderResponse response = cashfreeApiClient.createOrder(request, payment.getId().toString());
            payment.setProvider("cashfree");
            payment.setProviderOrderId(response.orderId() != null ? response.orderId() : payment.getPaymentReference());
            payment.setProviderCfOrderId(response.cfOrderId());
            payment.setPaymentSessionId(response.paymentSessionId());
            payment.setStatus(PaymentStatus.ORDER_CREATED);
            payment.setSplitApplied(splitApplied);
            payment.setCashfreeVendorId(vendorId);
            payment = paymentRepository.save(payment);
            log.info(
                    "Cashfree order created paymentId={} orderId={} split={}",
                    payment.getId(),
                    payment.getProviderOrderId(),
                    splitApplied
            );
            return toCheckoutResponse(payment);
        } catch (CashfreeApiException ex) {
            payment.setFailureReason("Cashfree order creation failed");
            paymentRepository.save(payment);
            throw new BadRequestException("Unable to start payment checkout. Please try again.");
        }
    }

    @Transactional
    public PaymentVerifyResponse verifyPayment(UUID paymentId, UUID requesterUserId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        assertPayer(payment, requesterUserId);

        if (payment.getStatus().isTerminalPaid()) {
            return toVerifyResponse(payment, "Payment already confirmed");
        }

        if (!cashfreeProperties.isConfigured()) {
            throw new BadRequestException(
                    "Cashfree is not configured. Configure CASHFREE_APP_ID/SECRET or use the development confirm path."
            );
        }

        String orderId = payment.getProviderOrderId() != null
                ? payment.getProviderOrderId()
                : payment.getPaymentReference();
        try {
            CashfreeOrderResponse order = cashfreeApiClient.getOrder(orderId);
            String status = order.orderStatus() == null ? "" : order.orderStatus().toUpperCase(Locale.ROOT);
            payment.setProviderPaymentStatus(status);
            paymentRepository.save(payment);

            if ("PAID".equals(status)) {
                payment = paymentFulfillmentService.markPaid(
                        payment.getId(),
                        null,
                        status,
                        order.cfOrderId()
                );
                return toVerifyResponse(payment, "Payment successful");
            }
            if ("ACTIVE".equals(status) || "PENDING".equals(status)) {
                payment.setStatus(PaymentStatus.PENDING);
                paymentRepository.save(payment);
                return toVerifyResponse(payment, "Payment is still pending");
            }
            if ("EXPIRED".equals(status) || "TERMINATED".equals(status)) {
                payment = paymentFulfillmentService.markCancelled(payment.getId(), "Order " + status);
                return toVerifyResponse(payment, "Payment was cancelled or expired");
            }
            return toVerifyResponse(payment, "Payment status: " + status);
        } catch (CashfreeApiException ex) {
            throw new BadRequestException("Unable to verify payment with Cashfree");
        }
    }

    private CheckoutSessionResponse toCheckoutResponse(Payment payment) {
        return new CheckoutSessionResponse(
                payment.getId(),
                payment.getPaymentReference(),
                payment.getProviderOrderId(),
                payment.getPaymentSessionId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus().name(),
                cashfreeProperties.frontendMode(),
                true,
                cashfreeProperties.returnUrl()
        );
    }

    private PaymentVerifyResponse toVerifyResponse(Payment payment, String message) {
        PurchasedLearningPackage purchase = payment.getLearningPackagePurchase();
        return new PaymentVerifyResponse(
                payment.getId(),
                payment.getPaymentReference(),
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getConfirmedAt(),
                purchase == null ? null : purchase.getId(),
                purchase == null ? null : purchase.getRemainingClassCount(),
                message
        );
    }

    private Optional<MentorPayoutProfile> resolvePayoutProfile(Payment payment) {
        UUID mentorId = null;
        if (payment.getBooking() != null) {
            mentorId = payment.getBooking().getMentor().getId();
        } else if (payment.getLearningPackagePurchase() != null) {
            mentorId = payment.getLearningPackagePurchase().getMentor().getId();
        }
        if (mentorId == null) {
            return Optional.empty();
        }
        return marketplacePayoutService.findByMentorId(mentorId);
    }

    private static void assertPayer(Payment payment, UUID requesterUserId) {
        UUID payerId = resolvePayer(payment).getId();
        if (!Objects.equals(payerId, requesterUserId)) {
            throw new ResourceNotFoundException("Payment not found: " + payment.getId());
        }
    }

    private static User resolvePayer(Payment payment) {
        if (payment.getBooking() != null) {
            return payment.getBooking().getMentee();
        }
        if (payment.getLearningPackagePurchase() != null) {
            return payment.getLearningPackagePurchase().getMentee();
        }
        throw new BadRequestException("Payment is not linked to a payer");
    }

    private static String buildOrderNote(Payment payment) {
        if (payment.isPackagePurchasePayment()) {
            return "MentiMentor package " + payment.getLearningPackagePurchase().getPackageType().name();
        }
        return "MentiMentor session payment";
    }

    private static String customerPhone(User user) {
        String digits = user.getPhoneNumber() == null ? "" : user.getPhoneNumber().replaceAll("\\D", "");
        if (digits.length() >= 10) {
            return digits.substring(digits.length() - 10);
        }
        return "9999999999";
    }

    private static String customerEmail(User user) {
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail();
        }
        return "learner+" + user.getId().toString().substring(0, 8) + "@mentimentor.com";
    }

    private static String customerName(User user) {
        String first = user.getFirstName() == null ? "" : user.getFirstName().trim();
        String last = user.getLastName() == null ? "" : user.getLastName().trim();
        String combined = (first + " " + last).trim();
        if (combined.length() >= 3) {
            return combined;
        }
        return "Learner";
    }
}
