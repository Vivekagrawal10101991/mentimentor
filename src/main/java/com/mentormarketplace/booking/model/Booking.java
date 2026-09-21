package com.mentormarketplace.booking.model;

import com.mentormarketplace.calendar.model.CalendarSyncStatus;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "mentee_id", nullable = false)
    private User mentee;

    @ManyToOne(optional = false)
    @JoinColumn(name = "mentor_id", nullable = false)
    private Mentor mentor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private BookingType type;

    @Column(name = "package_id")
    private UUID packageId;

    /** When set, this session redeems one class from a purchased learning package (no per-session charge). */
    @Column(name = "purchased_learning_package_id")
    private UUID purchasedLearningPackageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_mode", length = 16)
    private SessionMode sessionMode;

    @Column(length = 500)
    private String notes;

    @Column(name = "scheduled_time")
    private Instant scheduledTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookingStatus status;

    @Column(name = "session_start_otp", length = 8)
    private String sessionStartOtp;

    @Column(name = "session_start_otp_expires_at")
    private Instant sessionStartOtpExpiresAt;

    @Column(name = "session_start_otp_issued_at")
    private Instant sessionStartOtpIssuedAt;

    @Column(name = "start_time")
    private Instant startTime;

    @Column(name = "end_time")
    private Instant endTime;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "total_amount", precision = 14, scale = 2)
    private BigDecimal totalAmount;

    /** Live meeting infrastructure for this class (MVP: Google Meet). */
    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_provider", length = 32)
    private MeetingProvider meetingProvider;

    /** Provider-specific join URL for this booking only (never a public profile room). */
    @Column(name = "meeting_url", length = 512)
    private String meetingUrl;

    /** Google Calendar event id on the mentor's primary calendar (idempotency key for sync). */
    @Column(name = "google_calendar_event_id", length = 256)
    private String googleCalendarEventId;

    /** Google Meet conference id / reference when available. */
    @Column(name = "google_meet_conference_id", length = 256)
    private String googleMeetConferenceId;

    /** Stable request id used for conferenceData.createRequest (prevents duplicate Meet rooms). */
    @Column(name = "google_meet_request_id", length = 64)
    private String googleMeetRequestId;

    @Column(name = "google_calendar_html_link", length = 1024)
    private String googleCalendarHtmlLink;

    @Enumerated(EnumType.STRING)
    @Column(name = "calendar_sync_status", length = 32)
    private CalendarSyncStatus calendarSyncStatus = CalendarSyncStatus.NONE;

    @Column(name = "calendar_sync_error", length = 512)
    private String calendarSyncError;

    @Column(name = "calendar_synced_at")
    private Instant calendarSyncedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    /** Optimistic lock to reduce double-booking races on the same row. */
    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "mentor_joined_at")
    private Instant mentorJoinedAt;

    @Column(name = "mentee_joined_at")
    private Instant menteeJoinedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    public UUID getId() {
        return id;
    }

    public User getMentee() {
        return mentee;
    }

    public void setMentee(User mentee) {
        this.mentee = mentee;
    }

    public Mentor getMentor() {
        return mentor;
    }

    public void setMentor(Mentor mentor) {
        this.mentor = mentor;
    }

    public BookingType getType() {
        return type;
    }

    public void setType(BookingType type) {
        this.type = type;
    }

    public Instant getScheduledTime() {
        return scheduledTime;
    }

    public void setScheduledTime(Instant scheduledTime) {
        this.scheduledTime = scheduledTime;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public String getSessionStartOtp() {
        return sessionStartOtp;
    }

    public void setSessionStartOtp(String sessionStartOtp) {
        this.sessionStartOtp = sessionStartOtp;
    }

    public Instant getSessionStartOtpExpiresAt() {
        return sessionStartOtpExpiresAt;
    }

    public void setSessionStartOtpExpiresAt(Instant sessionStartOtpExpiresAt) {
        this.sessionStartOtpExpiresAt = sessionStartOtpExpiresAt;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }

    public Long getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Long durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getPackageId() {
        return packageId;
    }

    public void setPackageId(UUID packageId) {
        this.packageId = packageId;
    }

    public UUID getPurchasedLearningPackageId() {
        return purchasedLearningPackageId;
    }

    public void setPurchasedLearningPackageId(UUID purchasedLearningPackageId) {
        this.purchasedLearningPackageId = purchasedLearningPackageId;
    }

    public boolean isPackageRedemption() {
        return purchasedLearningPackageId != null;
    }

    public SessionMode getSessionMode() {
        return sessionMode;
    }

    public void setSessionMode(SessionMode sessionMode) {
        this.sessionMode = sessionMode;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getSessionStartOtpIssuedAt() {
        return sessionStartOtpIssuedAt;
    }

    public void setSessionStartOtpIssuedAt(Instant sessionStartOtpIssuedAt) {
        this.sessionStartOtpIssuedAt = sessionStartOtpIssuedAt;
    }

    public MeetingProvider getMeetingProvider() {
        return meetingProvider;
    }

    public void setMeetingProvider(MeetingProvider meetingProvider) {
        this.meetingProvider = meetingProvider;
    }

    public String getMeetingUrl() {
        return meetingUrl;
    }

    public void setMeetingUrl(String meetingUrl) {
        this.meetingUrl = meetingUrl;
    }

    public boolean hasMeetingLink() {
        return meetingUrl != null && !meetingUrl.isBlank();
    }

    public Instant getMentorJoinedAt() {
        return mentorJoinedAt;
    }

    public void setMentorJoinedAt(Instant mentorJoinedAt) {
        this.mentorJoinedAt = mentorJoinedAt;
    }

    public Instant getMenteeJoinedAt() {
        return menteeJoinedAt;
    }

    public void setMenteeJoinedAt(Instant menteeJoinedAt) {
        this.menteeJoinedAt = menteeJoinedAt;
    }

    public String getGoogleCalendarEventId() {
        return googleCalendarEventId;
    }

    public void setGoogleCalendarEventId(String googleCalendarEventId) {
        this.googleCalendarEventId = googleCalendarEventId;
    }

    public String getGoogleMeetConferenceId() {
        return googleMeetConferenceId;
    }

    public void setGoogleMeetConferenceId(String googleMeetConferenceId) {
        this.googleMeetConferenceId = googleMeetConferenceId;
    }

    public String getGoogleMeetRequestId() {
        return googleMeetRequestId;
    }

    public void setGoogleMeetRequestId(String googleMeetRequestId) {
        this.googleMeetRequestId = googleMeetRequestId;
    }

    public String getGoogleCalendarHtmlLink() {
        return googleCalendarHtmlLink;
    }

    public void setGoogleCalendarHtmlLink(String googleCalendarHtmlLink) {
        this.googleCalendarHtmlLink = googleCalendarHtmlLink;
    }

    public CalendarSyncStatus getCalendarSyncStatus() {
        return calendarSyncStatus;
    }

    public void setCalendarSyncStatus(CalendarSyncStatus calendarSyncStatus) {
        this.calendarSyncStatus = calendarSyncStatus == null ? CalendarSyncStatus.NONE : calendarSyncStatus;
    }

    public String getCalendarSyncError() {
        return calendarSyncError;
    }

    public void setCalendarSyncError(String calendarSyncError) {
        this.calendarSyncError = calendarSyncError;
    }

    public Instant getCalendarSyncedAt() {
        return calendarSyncedAt;
    }

    public void setCalendarSyncedAt(Instant calendarSyncedAt) {
        this.calendarSyncedAt = calendarSyncedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Instant cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Long getVersion() {
        return version;
    }
}
