package com.mentormarketplace.parentaccess;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * A parent's sign-in. Kept apart from student and mentor accounts, so a family can share one phone
 * number. Exists only while at least one student is linked to it.
 */
@Entity
@Table(name = "parent_accounts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"phone_country_code", "phone_number"}))
public class ParentAccount {

    /** The only role in a parent's token. See SecurityConfig for what it opens. */
    public static final String ROLE = "parent";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "phone_country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ParentAccount() {}

    public ParentAccount(String countryCode, String phoneNumber) {
        this.countryCode = countryCode;
        this.phoneNumber = phoneNumber;
    }

    public UUID getId() {
        return id;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }
}
