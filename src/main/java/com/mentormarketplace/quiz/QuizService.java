package com.mentormarketplace.quiz;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.questionbank.BankQuestion;
import com.mentormarketplace.questionbank.BankQuestionRepository;
import com.mentormarketplace.quiz.QuizDtos.TopicResult;
import com.mentormarketplace.tutor.TutorAccessService;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Quizzes from approved multiple-choice questions. Marked here, so they cost nothing to run. */
@Service
public class QuizService {

    /** Enough for any student, and stops the whole bank being copied in a day. */
    static final int QUIZZES_PER_DAY = 30;
    private static final int REMEMBERED_QUIZZES = 50;
    private static final int SHOWN_QUIZZES = 10;

    private final QuizRepository quizzes;
    private final BankQuestionRepository questions;
    private final TutorAccessService accessService;
    private final UserRepository users;

    public QuizService(
            QuizRepository quizzes,
            BankQuestionRepository questions,
            TutorAccessService accessService,
            UserRepository users
    ) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.accessService = accessService;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public QuizDtos.Access access(UUID userId) {
        return new QuizDtos.Access(questions.hasQuizQuestions(), isUnlocked(userId));
    }

    @Transactional(readOnly = true)
    public QuizDtos.Overview overview(UUID userId) {
        List<Quiz> latest = quizzes.findByUser_IdOrderByIdDesc(userId, Limit.of(REMEMBERED_QUIZZES));
        return new QuizDtos.Overview(
                isUnlocked(userId)
                        ? questions.countQuizQuestions().stream().map(p -> new QuizDtos.Place(p.getSubject(),
                                p.getGrade(), p.getChapter(), p.getTopic(), p.getDifficulty(), p.getTotal())).toList()
                        : List.of(),
                latest.stream().limit(SHOWN_QUIZZES).map(QuizDtos.Summary::from).toList(),
                topicResults(latest));
    }

    @Transactional
    public QuizDtos.QuizView start(UUID userId, QuizDtos.StartRequest request) {
        if (!isUnlocked(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Quizzes open when you book and pay for a class on Mentimentor.");
        }
        if (quizzes.countByUser_IdAndCreatedAtAfter(userId, Instant.now().minus(Duration.ofDays(1)))
                >= QUIZZES_PER_DAY) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "That's a lot of quizzes for one day! Please come back tomorrow.");
        }
        List<Long> ids = new ArrayList<>(questions.findQuizQuestionIds(
                request.subject(), request.grade(), request.chapter(), request.topic(), request.difficulty()));
        if (ids.isEmpty()) {
            throw new BadRequestException("There are no questions for this choice yet. Try another one.");
        }
        Set<Long> seen = new HashSet<>();
        quizzes.findByUser_IdOrderByIdDesc(userId, Limit.of(REMEMBERED_QUIZZES))
                .forEach(quiz -> quiz.getItems().forEach(item -> seen.add(item.questionId())));
        Collections.shuffle(ids);
        ids.sort(Comparator.comparing(seen::contains));
        List<Long> picked = ids.subList(0, Math.min(request.size(), ids.size()));
        List<QuizItem> items = new ArrayList<>(
                questions.findAllById(picked).stream().map(QuizService::toItem).toList());
        Collections.shuffle(items);
        return QuizDtos.QuizView.from(quizzes.save(new Quiz(users.getReferenceById(userId), request.subject(),
                request.grade(), request.chapter(), request.topic(), request.difficulty(), items)));
    }

    @Transactional(readOnly = true)
    public QuizDtos.QuizView get(UUID userId, Long id) {
        return quizzes.findByIdAndUser_Id(id, userId).map(QuizDtos.QuizView::from).orElseThrow(QuizService::notFound);
    }

    /** Works even if access has ended since the quiz was started. A second try returns the first result. */
    @Transactional
    public QuizDtos.QuizView finish(UUID userId, Long id, List<List<Integer>> answers) {
        Quiz quiz = quizzes.findForMarking(id, userId).orElseThrow(QuizService::notFound);
        if (!quiz.isFinished()) {
            List<QuizItem> items = quiz.getItems();
            if (answers.size() != items.size()) {
                throw new BadRequestException("Send one answer for each question");
            }
            quiz.finish(IntStream.range(0, items.size()).mapToObj(n -> items.get(n).answered(answers.get(n))).toList());
        }
        return QuizDtos.QuizView.from(quiz);
    }

    /** How the student did by topic since then, weakest first. */
    @Transactional(readOnly = true)
    public List<TopicResult> topicsSince(UUID userId, Instant since) {
        return topicResults(quizzes.findByUser_IdAndFinishedAtGreaterThanEqualOrderByIdDesc(
                userId, since, Limit.of(REMEMBERED_QUIZZES)));
    }

    private boolean isUnlocked(UUID userId) {
        return accessService.accessUntil(userId, Instant.now()).isPresent();
    }

    private static List<TopicResult> topicResults(List<Quiz> latest) {
        Map<List<String>, TopicResult> byTopic = new LinkedHashMap<>();
        for (Quiz quiz : latest) {
            if (quiz.isFinished()) {
                for (QuizItem item : quiz.getItems()) {
                    byTopic.merge(
                            List.of(quiz.getSubject(), quiz.getGrade(), item.chapter(), item.topic()),
                            new TopicResult(quiz.getSubject(), quiz.getGrade(), item.chapter(), item.topic(),
                                    item.right() ? 1 : 0, 1),
                            (a, b) -> new TopicResult(a.subject(), a.grade(), a.chapter(), a.topic(),
                                    a.right() + b.right(), a.total() + b.total()));
                }
            }
        }
        return byTopic.values().stream()
                .sorted(Comparator.comparingDouble(t -> (double) t.right() / t.total()))
                .toList();
    }

    private static QuizItem toItem(BankQuestion q) {
        return new QuizItem(q.getId(), q.getChapter(), q.getTopic(), q.getDifficulty(), q.getText(),
                List.copyOf(q.getOptions()), q.getCorrectOptions().stream().sorted().toList(), q.getExplanation(),
                List.of());
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Quiz not found");
    }
}
