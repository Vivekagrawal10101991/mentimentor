package com.mentormarketplace.mentor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorExpertise;
import java.util.List;
import org.junit.jupiter.api.Test;

class MentorTrackVisibilityTest {

    @Test
    void academicMentorVisibleAfterVerificationEvenIfAssessmentsPending() {
        Mentor mentor = academicMentor("IN_PROGRESS", "UNDER_REVIEW");
        assertTrue(MentorTrack.isShowcasePubliclyVisible(mentor));
        mentor.setVerificationStatus("VERIFIED");
        assertTrue(MentorTrack.isShowcasePubliclyVisible(mentor));
    }

    @Test
    void academicMentorHiddenUntilVerificationSubmitted() {
        Mentor mentor = academicMentor("IN_PROGRESS", "PENDING");
        assertFalse(MentorTrack.isShowcasePubliclyVisible(mentor));
    }

    @Test
    void nonAcademicRequiresCompletedOnboarding() {
        Mentor mentor = nonAcademicMentor("IN_PROGRESS", "UNDER_REVIEW");
        assertFalse(MentorTrack.isShowcasePubliclyVisible(mentor));
        mentor.setOnboardingStatus("COMPLETED");
        assertTrue(MentorTrack.isShowcasePubliclyVisible(mentor));
    }

    private static Mentor academicMentor(String onboarding, String verification) {
        Mentor mentor = new Mentor();
        mentor.setOnboardingStatus(onboarding);
        mentor.setVerificationStatus(verification);
        mentor.setExpertise(List.of(new MentorExpertise("physics", "School Physics")));
        return mentor;
    }

    private static Mentor nonAcademicMentor(String onboarding, String verification) {
        Mentor mentor = new Mentor();
        mentor.setOnboardingStatus(onboarding);
        mentor.setVerificationStatus(verification);
        mentor.setExpertise(List.of(new MentorExpertise("makeup-beauty", "Everyday Makeup")));
        return mentor;
    }
}
