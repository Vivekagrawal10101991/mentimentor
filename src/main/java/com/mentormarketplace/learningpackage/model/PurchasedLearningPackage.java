package com.mentormarketplace.learningpackage.model;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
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
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "purchased_learning_packages")
public class PurchasedLearningPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id", nullable = false)
    private Mentor mentor;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "mentee_id", nullable = false)
    private User mentee;

    @Enumerated(EnumType.STRING)
    @Column(name = "package_type", nullable = false, length = 24)
    private LearningPackageType packageType;

    @Column(name = "purchased_class_count", nullable = false)
    private int purchasedClassCount;

    @Column(name = "remaining_class_count", nullable = false)
    private int remainingClassCount;

    @Column(name = "base_hourly_rate_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal baseHourlyRateSnapshot;

    @Column(name = "base_package_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal basePackageValue;

    @Column(name = "discount_percent_snapshot", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercentSnapshot;

    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "learner_paid_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal learnerPaidAmount;

    @Column(name = "platform_commission_percent_snapshot", nullable = false, precision = 5, scale = 2)
    private BigDecimal platformCommissionPercentSnapshot;

    @Column(name = "platform_commission_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal platformCommissionAmount;

    @Column(name = "mentor_payout_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal mentorPayoutAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private LearningPackageStatus status = LearningPackageStatus.PENDING_PAYMENT;

    @Column(name = "purchased_at")
    private Instant purchasedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Version
    private long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public Mentor getMentor() {
        return mentor;
    }

    public void setMentor(Mentor mentor) {
        this.mentor = mentor;
    }

    public User getMentee() {
        return mentee;
    }

    public void setMentee(User mentee) {
        this.mentee = mentee;
    }

    public LearningPackageType getPackageType() {
        return packageType;
    }

    public void setPackageType(LearningPackageType packageType) {
        this.packageType = packageType;
    }

    public int getPurchasedClassCount() {
        return purchasedClassCount;
    }

    public void setPurchasedClassCount(int purchasedClassCount) {
        this.purchasedClassCount = purchasedClassCount;
    }

    public int getRemainingClassCount() {
        return remainingClassCount;
    }

    public void setRemainingClassCount(int remainingClassCount) {
        this.remainingClassCount = remainingClassCount;
    }

    public BigDecimal getBaseHourlyRateSnapshot() {
        return baseHourlyRateSnapshot;
    }

    public void setBaseHourlyRateSnapshot(BigDecimal baseHourlyRateSnapshot) {
        this.baseHourlyRateSnapshot = baseHourlyRateSnapshot;
    }

    public BigDecimal getBasePackageValue() {
        return basePackageValue;
    }

    public void setBasePackageValue(BigDecimal basePackageValue) {
        this.basePackageValue = basePackageValue;
    }

    public BigDecimal getDiscountPercentSnapshot() {
        return discountPercentSnapshot;
    }

    public void setDiscountPercentSnapshot(BigDecimal discountPercentSnapshot) {
        this.discountPercentSnapshot = discountPercentSnapshot;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = discountAmount;
    }

    public BigDecimal getLearnerPaidAmount() {
        return learnerPaidAmount;
    }

    public void setLearnerPaidAmount(BigDecimal learnerPaidAmount) {
        this.learnerPaidAmount = learnerPaidAmount;
    }

    public BigDecimal getPlatformCommissionPercentSnapshot() {
        return platformCommissionPercentSnapshot;
    }

    public void setPlatformCommissionPercentSnapshot(BigDecimal platformCommissionPercentSnapshot) {
        this.platformCommissionPercentSnapshot = platformCommissionPercentSnapshot;
    }

    public BigDecimal getPlatformCommissionAmount() {
        return platformCommissionAmount;
    }

    public void setPlatformCommissionAmount(BigDecimal platformCommissionAmount) {
        this.platformCommissionAmount = platformCommissionAmount;
    }

    public BigDecimal getMentorPayoutAmount() {
        return mentorPayoutAmount;
    }

    public void setMentorPayoutAmount(BigDecimal mentorPayoutAmount) {
        this.mentorPayoutAmount = mentorPayoutAmount;
    }

    public LearningPackageStatus getStatus() {
        return status;
    }

    public void setStatus(LearningPackageStatus status) {
        this.status = status;
    }

    public Instant getPurchasedAt() {
        return purchasedAt;
    }

    public void setPurchasedAt(Instant purchasedAt) {
        this.purchasedAt = purchasedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public int completedClassCount() {
        return Math.max(0, purchasedClassCount - remainingClassCount);
    }
}
