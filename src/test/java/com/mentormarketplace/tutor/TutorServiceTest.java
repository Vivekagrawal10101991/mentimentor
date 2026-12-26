package com.mentormarketplace.tutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mentormarketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class TutorServiceTest {

    private final UUID userId = UUID.randomUUID();
    private final TutorAccessService access = mock(TutorAccessService.class);
    private final TutorDailyQuota quota = mock(TutorDailyQuota.class);
    private final TutorTurnRepository turns = mock(TutorTurnRepository.class);
    private final TutorAssistant assistant = mock(TutorAssistant.class);
    private final TutorActivityRepository activity = mock(TutorActivityRepository.class);

    @BeforeEach
    void paidStudent() {
        when(access.accessUntil(eq(userId), any())).thenReturn(Optional.of(Instant.MAX));
        when(quota.take(userId)).thenReturn("today");
        when(turns.save(any())).thenAnswer(call -> call.getArgument(0));
        when(turns.findByUser_IdOrderByIdDesc(any(), any())).thenReturn(List.of());
        when(assistant.answer(any(), any())).thenReturn("42");
    }

    @Test
    void savesTheAnswer() {
        assertEquals("42", service("key").ask(userId, " What is 6 x 7? ").turn().answer());
        verify(turns).save(argThat(t -> t.getQuestion().equals("What is 6 x 7?")));
        verify(activity).addQuestion(eq(userId), any());
        verify(quota, never()).giveBack(any());
    }

    @Test
    void refusesStudentsWhoHaveNotPaid() {
        when(access.accessUntil(eq(userId), any())).thenReturn(Optional.empty());
        assertRejected(HttpStatus.FORBIDDEN, "key");
        verifyNoInteractions(assistant, quota);
    }

    @Test
    void staysOffWithoutAKey() {
        assertRejected(HttpStatus.SERVICE_UNAVAILABLE, "");
        verifyNoInteractions(assistant, quota);
    }

    @Test
    void stopsAtTheDailyLimit() {
        when(quota.take(userId)).thenReturn(null);
        assertRejected(HttpStatus.TOO_MANY_REQUESTS, "key");
        verifyNoInteractions(assistant);
    }

    @Test
    void failedAnswerDoesNotUseUpAQuestion() {
        when(assistant.answer(any(), any())).thenThrow(new TutorUnavailableException("down"));
        assertRejected(HttpStatus.SERVICE_UNAVAILABLE, "key");
        verify(quota).giveBack("today");
        verifyNoInteractions(activity);
        verify(turns, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"3,3", "5,5", "9,9", "10,5", "104,9"})
    void sendsOnlyRecentTurns(long saved, int sent) {
        when(turns.countByUser_Id(userId)).thenReturn(saved);
        service("key").ask(userId, "Why?");
        verify(turns).findByUser_IdOrderByIdDesc(eq(userId), argThat(limit -> limit.max() == sent));
    }

    private void assertRejected(HttpStatus status, String key) {
        var ex = assertThrows(ResponseStatusException.class, () -> service(key).ask(userId, "Why?"));
        assertEquals(status, ex.getStatusCode());
    }

    private TutorService service(String key) {
        return new TutorService(
                new TutorProperties(key, "model", 20, 30), access, quota, turns, mock(UserRepository.class), assistant,
                activity);
    }
}
