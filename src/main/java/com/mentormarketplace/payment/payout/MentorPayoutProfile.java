package com.mentormarketplace.payment.payout;

import com.mentormarketplace.mentor.model.Mentor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Mentor payout / Cashfree Easy Split vendor linkage.
 * Never expose full bank account numbers on public mentor profiles.
 */
@Entity
@Table(name = "mentor_payout_profiles")
public class MentorPayoutProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id", nullable = false, unique = true)
    private Mentor mentor;

    @Column(name = "cashfree_vendor_id", length = 64, unique = true)
    private String cashfreeVendorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vendor_status", nullable = false, length = 24)
    private MentorVendorStatus vendorStatus = MentorVendorStatus.NOT_STARTED;

    @Column(name = "account_holder_name", length = 128)
    private String accountHolderName;

    /** Stored for settlement API calls; never returned in full via public APIs. */
    @Column(name = "bank_account_number", length = 32)
    private String bankAccountNumber;

    @Column(name = "bank_account_last4", length = 4)
    private String bankAccountLast4;

    @Column(name = "bank_ifsc", length = 16)
    private String bankIfsc;

    @Column(name = "upi_vpa", length = 128)
    private String upiVpa;

    @Column(name = "pan_last4", length = 4)
    private String panLast4;

    @Column(name = "failure_reason", length = 512)
    private String failureReason;

    @Column(name = "vendor_synced_at")
    private Instant vendorSyncedAt;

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

    public String getCashfreeVendorId() {
        return cashfreeVendorId;
    }

    public void setCashfreeVendorId(String cashfreeVendorId) {
        this.cashfreeVendorId = cashfreeVendorId;
    }

    public MentorVendorStatus getVendorStatus() {
        return vendorStatus;
    }

    public void setVendorStatus(MentorVendorStatus vendorStatus) {
        this.vendorStatus = vendorStatus;
    }

    public String getAccountHolderName() {
        return accountHolderName;
    }

    public void setAccountHolderName(String accountHolderName) {
        this.accountHolderName = accountHolderName;
    }

    public String getBankAccountNumber() {
        return bankAccountNumber;
    }

    public void setBankAccountNumber(String bankAccountNumber) {
        this.bankAccountNumber = bankAccountNumber;
    }

    public String getBankAccountLast4() {
        return bankAccountLast4;
    }

    public void setBankAccountLast4(String bankAccountLast4) {
        this.bankAccountLast4 = bankAccountLast4;
    }

    public String getBankIfsc() {
        return bankIfsc;
    }

    public void setBankIfsc(String bankIfsc) {
        this.bankIfsc = bankIfsc;
    }

    public String getUpiVpa() {
        return upiVpa;
    }

    public void setUpiVpa(String upiVpa) {
        this.upiVpa = upiVpa;
    }

    public String getPanLast4() {
        return panLast4;
    }

    public void setPanLast4(String panLast4) {
        this.panLast4 = panLast4;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getVendorSyncedAt() {
        return vendorSyncedAt;
    }

    public void setVendorSyncedAt(Instant vendorSyncedAt) {
        this.vendorSyncedAt = vendorSyncedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isSettlementReady() {
        return vendorStatus == MentorVendorStatus.ACTIVE
                && cashfreeVendorId != null
                && !cashfreeVendorId.isBlank();
    }
}
