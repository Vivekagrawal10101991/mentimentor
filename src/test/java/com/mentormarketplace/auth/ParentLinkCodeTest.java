package com.mentormarketplace.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.auth.dto.VerifyOtpRequest;
import com.mentormarketplace.auth.repository.OtpRedisRepository;
import com.mentormarketplace.auth.service.impl.OtpAuthServiceImpl;
import com.mentormarketplace.auth.sms.OtpSmsSender;
import com.mentormarketplace.common.exception.OtpExpiredException;
import com.mentormarketplace.config.AdminProperties;
import com.mentormarketplace.config.JwtProperties;
import com.mentormarketplace.config.OtpProperties;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A parent hands their code to a child, so it must not open anything else of the parent's. */
class ParentLinkCodeTest {

    private final UUID student = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();
    private final VerifyOtpRequest code = new VerifyOtpRequest(requestId, "1234", null);
    private final OtpRedisRepository codes = mock(OtpRedisRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final OtpProperties properties = mock(OtpProperties.class);
    private final OtpAuthServiceImpl service = new OtpAuthServiceImpl(codes, users, properties,
            mock(JwtTokenService.class), mock(JwtProperties.class), mock(OtpSmsSender.class),
            mock(AdminProperties.class));

    @Test
    void linkCodeWorksOnlyForTheStudentWhoAskedForIt() {
        stored(student);
        assertThrows(OtpExpiredException.class, () -> service.verifyOtp(code));
        assertThrows(OtpExpiredException.class, () -> service.verifyPhone(code));
        assertThrows(OtpExpiredException.class, () -> service.verifyParentLinkOtp(UUID.randomUUID(), code));
        verify(users, never()).save(any());
        verify(codes, never()).delete(any());
        assertEquals("9800000000", service.verifyParentLinkOtp(student, code).phoneNumber());
        verify(codes).delete(requestId);
    }

    @Test
    void signInCodeCannotLinkAParent() {
        stored(null);
        assertThrows(OtpExpiredException.class, () -> service.verifyParentLinkOtp(student, code));
        assertEquals("9800000000", service.verifyPhone(code).phoneNumber());
    }

    private void stored(UUID parentOf) {
        when(properties.maxAttempts()).thenReturn(3);
        when(codes.findByOtpRequestId(requestId)).thenReturn(Optional.of(new OtpRedisRepository.OtpMeta(
                "1234", requestId, 0, Instant.now().plusSeconds(60), "+91", "9800000000", parentOf)));
    }
}
