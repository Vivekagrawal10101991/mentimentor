package com.mentormarketplace.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.questionbank.BankQuestionRepository;
import com.mentormarketplace.questionbank.Difficulty;
import com.mentormarketplace.tutor.TutorAccessService;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class QuizServiceTest {

    private static final QuizDtos.StartRequest FIVE =
            new QuizDtos.StartRequest("Physics", "Class 10", null, null, null, 5);

    private final UUID userId = UUID.randomUUID();
    private final QuizRepository quizzes = mock(QuizRepository.class);
    private final BankQuestionRepository questions = mock(BankQuestionRepository.class);
    private final TutorAccessService access = mock(TutorAccessService.class);
    private final QuizService service = new QuizService(quizzes, questions, access, mock(UserRepository.class));

    @BeforeEach
    void paidStudent() {
        when(access.accessUntil(eq(userId), any())).thenReturn(Optional.of(Instant.MAX));
        when(quizzes.save(any())).thenAnswer(call -> call.getArgument(0));
        when(quizzes.findByUser_IdOrderByIdDesc(any(), any())).thenReturn(List.of());
    }

    @Test
    void picksQuestionsTheStudentHasNotSeenFirst() {
        when(questions.findQuizQuestionIds("Physics", "Class 10", null, null, null))
                .thenReturn(LongStream.rangeClosed(1, 8).boxed().toList());
        when(quizzes.findByUser_IdOrderByIdDesc(any(), any())).thenReturn(List.of(
                quiz(item(1, List.of(0)), item(2, List.of(0)), item(3, List.of(0)), item(4, List.of(0)))));

        service.start(userId, FIVE);

        ArgumentCaptor<Iterable<Long>> picked = ArgumentCaptor.captor();
        verify(questions).findAllById(picked.capture());
        Set<Long> ids = new HashSet<>();
        picked.getValue().forEach(ids::add);
        assertEquals(5, ids.size());
        assertTrue(ids.containsAll(Set.of(5L, 6L, 7L, 8L)));
    }

    @Test
    void refusesUnpaidStudentsTooManyQuizzesAndEmptyChoices() {
        assertThrows(BadRequestException.class, () -> service.start(userId, FIVE));
        when(quizzes.countByUser_IdAndCreatedAtAfter(eq(userId), any())).thenReturn((long) QuizService.QUIZZES_PER_DAY);
        assertRejected(HttpStatus.TOO_MANY_REQUESTS);
        when(access.accessUntil(eq(userId), any())).thenReturn(Optional.empty());
        assertRejected(HttpStatus.FORBIDDEN);
        verify(quizzes, never()).save(any());
    }

    @Test
    void hidesAnswersUntilFinishedThenMarksOnce() {
        Quiz quiz = quiz(item(1, List.of(1)), item(2, List.of(0, 2)), item(3, List.of(0, 2)), item(4, List.of(0)));
        when(quizzes.findByIdAndUser_Id(7L, userId)).thenReturn(Optional.of(quiz));
        when(quizzes.findForMarking(7L, userId)).thenReturn(Optional.of(quiz));

        QuizDtos.Item before = service.get(userId, 7L).items().getFirst();
        assertNull(before.correctOptions());
        assertNull(before.explanation());

        // Right, right in another order, only half of it, unanswered.
        var result = service.finish(userId, 7L, List.of(List.of(1), List.of(2, 0), List.of(0), List.of()));
        assertEquals(2, result.summary().score());
        assertEquals(List.of(true, true, false, false), result.items().stream().map(QuizDtos.Item::right).toList());
        assertEquals("Because", result.items().getFirst().explanation());

        var again = service.finish(userId, 7L, List.of(List.of(1), List.of(0, 2), List.of(0, 2), List.of(0)));
        assertEquals(2, again.summary().score(), "answers can't be changed after seeing the result");
    }

    @Test
    void refusesMissingAnswersAndOtherStudentsQuizzes() {
        when(quizzes.findForMarking(7L, userId)).thenReturn(Optional.of(quiz(item(1, List.of(1)))));
        assertThrows(BadRequestException.class, () -> service.finish(userId, 7L, List.of()));
        assertThrows(ResourceNotFoundException.class, () -> service.finish(UUID.randomUUID(), 7L, List.of()));
        assertThrows(ResourceNotFoundException.class, () -> service.get(userId, 8L));
    }

    @Test
    void showsTheWeakestTopicFirst() {
        Quiz quiz = quiz(item(1, List.of(0)), topic("Lenses", item(2, List.of(1))), item(3, List.of(0)));
        quiz.finish(quiz.getItems().stream().map(i -> i.answered(List.of(0))).toList());
        when(quizzes.findByUser_IdOrderByIdDesc(any(), any())).thenReturn(List.of(quiz, quiz(item(4, List.of(0)))));

        var topics = service.overview(userId).topics();
        assertEquals(List.of("Lenses", "Mirrors"), topics.stream().map(QuizDtos.TopicResult::topic).toList());
        assertEquals(2, topics.getLast().right());
        assertEquals(2, topics.getLast().total(), "unfinished quizzes don't count");
    }

    private void assertRejected(HttpStatus status) {
        assertEquals(status, assertThrows(ResponseStatusException.class,
                () -> service.start(userId, FIVE)).getStatusCode());
    }

    private static Quiz quiz(QuizItem... items) {
        return new Quiz(null, "Physics", "Class 10", null, null, null, List.of(items));
    }

    private static QuizItem item(long id, List<Integer> correct) {
        return new QuizItem(id, "Light", "Mirrors", Difficulty.EASY, "Q" + id, List.of("a", "b", "c"), correct,
                "Because", List.of());
    }

    private static QuizItem topic(String topic, QuizItem i) {
        return new QuizItem(i.questionId(), i.chapter(), topic, i.difficulty(), i.text(), i.options(),
                i.correctOptions(), i.explanation(), i.chosen());
    }
}
