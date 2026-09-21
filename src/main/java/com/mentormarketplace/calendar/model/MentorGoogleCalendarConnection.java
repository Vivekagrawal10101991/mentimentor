package com.mentormarketplace.calendar.model;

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

@Entity
@Table(name = "mentor_google_calendar_connections")
public class MentorGoogleCalendarConnection {

    public static final String PRIMARY_CALENDAR_ID = "primary";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "mentor_id", nullable = false, unique = true)
    private Mentor mentor;

    /** Google account subject (stable identifier from tokeninfo / id_token). */
    @Column(name = "google_subject", nullable = false, length = 128)
    private String googleSubject;

    @Column(name = "google_email", length = 320)
    private String googleEmail;

    /** AES-GCM ciphertext of the refresh token (never log or expose). */
    @Column(name = "encrypted_refresh_token", nullable = false, length = 2048)
    private String encryptedRefreshToken;

    @Column(name = "access_token_expires_at")
    private Instant accessTokenExpiresAt;

    /** Space-separated OAuth scopes granted. */
    @Column(name = "scopes_granted", nullable = false, length = 1024)
    private String scopesGranted;

    /**
     * Selected calendar for MVP is always {@link #PRIMARY_CALENDAR_ID}.
     * Kept as a column so a calendar picker can be added later without a migration redesign.
     */
    @Column(name = "selected_calendar_id", nullable = false, length = 256)
    private String selectedCalendarId = PRIMARY_CALENDAR_ID;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private GoogleCalendarConnectionStatus status = GoogleCalendarConnectionStatus.CONNECTED;

    @Column(name = "last_error", length = 512)
    private String lastError;

    @Column(name = "connected_at")
    private Instant connectedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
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

    public String getGoogleSubject() {
        return googleSubject;
    }

    public void setGoogleSubject(String googleSubject) {
        this.googleSubject = googleSubject;
    }

    public String getGoogleEmail() {
        return googleEmail;
    }

    public void setGoogleEmail(String googleEmail) {
        this.googleEmail = googleEmail;
    }

    public String getEncryptedRefreshToken() {
        return encryptedRefreshToken;
    }

    public void setEncryptedRefreshToken(String encryptedRefreshToken) {
        this.encryptedRefreshToken = encryptedRefreshToken;
    }

    public Instant getAccessTokenExpiresAt() {
        return accessTokenExpiresAt;
    }

    public void setAccessTokenExpiresAt(Instant accessTokenExpiresAt) {
        this.accessTokenExpiresAt = accessTokenExpiresAt;
    }

    public String getScopesGranted() {
        return scopesGranted;
    }

    public void setScopesGranted(String scopesGranted) {
        this.scopesGranted = scopesGranted;
    }

    public String getSelectedCalendarId() {
        return selectedCalendarId;
    }

    public void setSelectedCalendarId(String selectedCalendarId) {
        this.selectedCalendarId = selectedCalendarId;
    }

    public GoogleCalendarConnectionStatus getStatus() {
        return status;
    }

    public void setStatus(GoogleCalendarConnectionStatus status) {
        this.status = status;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public Instant getConnectedAt() {
        return connectedAt;
    }

    public void setConnectedAt(Instant connectedAt) {
        this.connectedAt = connectedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isUsable() {
        return status == GoogleCalendarConnectionStatus.CONNECTED
                && encryptedRefreshToken != null
                && !encryptedRefreshToken.isBlank();
    }
}
