package com.mentormarketplace.request.model;

import com.mentormarketplace.user.model.User;
import com.mentormarketplace.mentor.model.Mentor;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "learning_requests")
public class LearningRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "mentee_id", nullable = false)
    private User mentee;

    @ManyToOne
    @JoinColumn(name = "assigned_mentor_id")
    private Mentor assignedMentor;

    @Column(nullable = false, length = 128)
    private String category;

    @Column(nullable = false, length = 128)
    private String subcategory;

    @Column(nullable = false, length = 16)
    private String mode;

    @Column(name = "schedule_type", nullable = false, length = 16)
    private String scheduleType;

    @Column(name = "preferred_schedule", length = 512)
    private String preferredSchedule;

    @Column(name = "location_preference", length = 512)
    private String locationPreference;

    /** AT_MENTOR (go to mentor) or INVITE_MENTOR; used when mode is offline. */
    @Column(name = "offline_venue_type", length = 32)
    private String offlineVenueType;

    /** academic | non-academic */
    @Column(name = "request_track", length = 32)
    private String requestTrack;

    /** Comma-separated goal ids for non-academic requests. */
    @Column(name = "goals", length = 512)
    private String goals;

    @Column(name = "current_level", length = 64)
    private String currentLevel;

    /** Comma-separated learning preference ids. */
    @Column(name = "learning_preferences", length = 512)
    private String learningPreferences;

    /** Comma-separated additional skill labels. */
    @Column(name = "additional_skills", length = 512)
    private String additionalSkills;

    @Column(name = "other_description", length = 512)
    private String otherDescription;

    @Column(nullable = false, length = 24)
    private String status;

    /** Set when mentor accepts; mentor must confirm before this instant. */
    @Column(name = "confirmation_expires_at")
    private Instant confirmationExpiresAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    public UUID getId() { return id; }
    public User getMentee() { return mentee; }
    public void setMentee(User mentee) { this.mentee = mentee; }
    public Mentor getAssignedMentor() { return assignedMentor; }
    public void setAssignedMentor(Mentor assignedMentor) { this.assignedMentor = assignedMentor; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getSubcategory() { return subcategory; }
    public void setSubcategory(String subcategory) { this.subcategory = subcategory; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getScheduleType() { return scheduleType; }
    public void setScheduleType(String scheduleType) { this.scheduleType = scheduleType; }
    public String getPreferredSchedule() { return preferredSchedule; }
    public void setPreferredSchedule(String preferredSchedule) { this.preferredSchedule = preferredSchedule; }
    public String getLocationPreference() { return locationPreference; }
    public void setLocationPreference(String locationPreference) { this.locationPreference = locationPreference; }
    public String getOfflineVenueType() { return offlineVenueType; }
    public void setOfflineVenueType(String offlineVenueType) { this.offlineVenueType = offlineVenueType; }
    public String getRequestTrack() { return requestTrack; }
    public void setRequestTrack(String requestTrack) { this.requestTrack = requestTrack; }
    public String getGoals() { return goals; }
    public void setGoals(String goals) { this.goals = goals; }
    public String getCurrentLevel() { return currentLevel; }
    public void setCurrentLevel(String currentLevel) { this.currentLevel = currentLevel; }
    public String getLearningPreferences() { return learningPreferences; }
    public void setLearningPreferences(String learningPreferences) { this.learningPreferences = learningPreferences; }
    public String getAdditionalSkills() { return additionalSkills; }
    public void setAdditionalSkills(String additionalSkills) { this.additionalSkills = additionalSkills; }
    public String getOtherDescription() { return otherDescription; }
    public void setOtherDescription(String otherDescription) { this.otherDescription = otherDescription; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getConfirmationExpiresAt() { return confirmationExpiresAt; }
    public void setConfirmationExpiresAt(Instant confirmationExpiresAt) {
        this.confirmationExpiresAt = confirmationExpiresAt;
    }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
