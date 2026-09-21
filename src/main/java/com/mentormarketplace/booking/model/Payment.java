package com.mentormarketplace.booking.model;

import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Session payment target. Null when this payment is for a learning package purchase. */
    @ManyToOne(optional = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = true)
    private Booking booking;

    /** Package purchase target. Null for classic session payments. */
    @ManyToOne(optional = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "learning_package_purchase_id", nullable = true)
    private PurchasedLearningPackage learningPackagePurchase;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 8)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PaymentStatus status = PaymentStatus.INITIATED;

    @Column(name = "platform_fee_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal platformFeePercent;

    @Column(name = "platform_fee_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal platformFeeAmount;

    @Column(name = "mentor_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal mentorAmount;

    @Column(name = "payment_reference", nullable = false, unique = true, length = 64)
    private String paymentReference;

    @Column(length = 32)
    private String provider = "cashfree";

    @Column(name = "provider_transaction_id", length = 128)
    private String providerTransactionId;

    /** Cashfree order_id (merchant order id) — typically equals paymentReference. */
    @Column(name = "provider_order_id", length = 128)
    private String providerOrderId;

    /** Cashfree cf_order_id. */
    @Column(name = "provider_cf_order_id", length = 64)
    private String providerCfOrderId;

    @Column(name = "payment_session_id", length = 512)
    private String paymentSessionId;

    @Column(name = "provider_payment_id", length = 128)
    private String providerPaymentId;

    @Column(name = "provider_payment_status", length = 64)
    private String providerPaymentStatus;

    @Column(name = "split_applied", nullable = false)
    private boolean splitApplied = false;

    @Column(name = "cashfree_vendor_id", length = 64)
    private String cashfreeVendorId;

    @Column(name = "failure_reason", length = 512)
    private String failureReason;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public PurchasedLearningPackage getLearningPackagePurchase() {
        return learningPackagePurchase;
    }

    public void setLearningPackagePurchase(PurchasedLearningPackage learningPackagePurchase) {
        this.learningPackagePurchase = learningPackagePurchase;
    }

    public boolean isPackagePurchasePayment() {
        return learningPackagePurchase != null;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public BigDecimal getPlatformFeePercent() {
        return platformFeePercent;
    }

    public void setPlatformFeePercent(BigDecimal platformFeePercent) {
        this.platformFeePercent = platformFeePercent;
    }

    public BigDecimal getPlatformFeeAmount() {
        return platformFeeAmount;
    }

    public void setPlatformFeeAmount(BigDecimal platformFeeAmount) {
        this.platformFeeAmount = platformFeeAmount;
    }

    public BigDecimal getMentorAmount() {
        return mentorAmount;
    }

    public void setMentorAmount(BigDecimal mentorAmount) {
        this.mentorAmount = mentorAmount;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getProviderTransactionId() {
        return providerTransactionId;
    }

    public void setProviderTransactionId(String providerTransactionId) {
        this.providerTransactionId = providerTransactionId;
    }

    public String getProviderOrderId() {
        return providerOrderId;
    }

    public void setProviderOrderId(String providerOrderId) {
        this.providerOrderId = providerOrderId;
    }

    public String getProviderCfOrderId() {
        return providerCfOrderId;
    }

    public void setProviderCfOrderId(String providerCfOrderId) {
        this.providerCfOrderId = providerCfOrderId;
    }

    public String getPaymentSessionId() {
        return paymentSessionId;
    }

    public void setPaymentSessionId(String paymentSessionId) {
        this.paymentSessionId = paymentSessionId;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public void setProviderPaymentId(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
    }

    public String getProviderPaymentStatus() {
        return providerPaymentStatus;
    }

    public void setProviderPaymentStatus(String providerPaymentStatus) {
        this.providerPaymentStatus = providerPaymentStatus;
    }

    public boolean isSplitApplied() {
        return splitApplied;
    }

    public void setSplitApplied(boolean splitApplied) {
        this.splitApplied = splitApplied;
    }

    public String getCashfreeVendorId() {
        return cashfreeVendorId;
    }

    public void setCashfreeVendorId(String cashfreeVendorId) {
        this.cashfreeVendorId = cashfreeVendorId;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(Instant confirmedAt) {
        this.confirmedAt = confirmedAt;
    }
}
