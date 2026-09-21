package com.mentormarketplace.booking.meeting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mentormarketplace.booking.model.MeetingProvider;
import com.mentormarketplace.common.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GoogleMeetManualProviderTest {

    private GoogleMeetManualProvider provider;

    @BeforeEach
    void setUp() {
        provider = new GoogleMeetManualProvider();
    }

    @Test
    void providerIsGoogleMeet() {
        assertEquals(MeetingProvider.GOOGLE_MEET, provider.provider());
    }

    @Test
    void acceptsValidMeetUrl() {
        String normalized = provider.normalizeAndValidateMeetingUrl(
                "  https://meet.google.com/abc-defg-hij  "
        );
        assertEquals("https://meet.google.com/abc-defg-hij", normalized);
    }

    @Test
    void rejectsNonHttps() {
        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> provider.normalizeAndValidateMeetingUrl("http://meet.google.com/abc-defg-hij")
        );
        assertTrue(ex.getMessage().toLowerCase().contains("https"));
    }

    @Test
    void rejectsArbitraryHost() {
        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> provider.normalizeAndValidateMeetingUrl("https://evil.example/meet")
        );
        assertTrue(ex.getMessage().contains("meet.google.com"));
    }

    @Test
    void rejectsBlank() {
        assertThrows(
                BadRequestException.class,
                () -> provider.normalizeAndValidateMeetingUrl("   ")
        );
    }

    @Test
    void rejectsRootPathOnly() {
        assertThrows(
                BadRequestException.class,
                () -> provider.normalizeAndValidateMeetingUrl("https://meet.google.com/")
        );
    }
}
