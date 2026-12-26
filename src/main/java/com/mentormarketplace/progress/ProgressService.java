package com.mentormarketplace.progress;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.quiz.QuizRepository;
import com.mentormarketplace.quiz.QuizRepository.FinishedQuiz;
import com.mentormarketplace.quiz.QuizService;
import com.mentormarketplace.tutor.TutorActivityRepository;
import com.mentormarketplace.tutor.TutorTurnRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Brings together what a student, or their parent, sees on the performance page. */
@Service
public class ProgressService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final Set<Integer> PERIODS = Set.of(7, 30, 90);
    private static final int SHOWN_QUIZZES = 12;
    private static final int SHOWN_QUESTIONS = 10;
    private static final int SHOWN_CLASSES = 10;

    private final QuizRepository quizzes;
    private final QuizService quizService;
    private final TutorActivityRepository tutorActivity;
    private final TutorTurnRepository tutorTurns;
    private final ClassFeedbackRepository feedback;

    public ProgressService(
            QuizRepository quizzes,
            QuizService quizService,
            TutorActivityRepository tutorActivity,
            TutorTurnRepository tutorTurns,
            ClassFeedbackRepository feedback
    ) {
        this.quizzes = quizzes;
        this.quizService = quizService;
        this.tutorActivity = tutorActivity;
        this.tutorTurns = tutorTurns;
        this.feedback = feedback;
    }

    @Transactional(readOnly = true)
    public ProgressDtos.Progress progress(UUID studentId, int days) {
        if (!PERIODS.contains(days)) {
            throw new BadRequestException("Choose 7, 30 or 90 days");
        }
        LocalDate to = LocalDate.now(INDIA);
        LocalDate from = to.minusDays(days - 1);
        Instant since = from.atStartOfDay(INDIA).toInstant();
        return new ProgressDtos.Progress(
                from, to, quizzes(studentId, since), tutor(studentId, from, since), feedback(studentId, since));
    }

    private ProgressDtos.Quizzes quizzes(UUID studentId, Instant since) {
        List<FinishedQuiz> finished = quizzes.findFinishedSince(studentId, since);
        return new ProgressDtos.Quizzes(
                finished.size(),
                finished.stream().mapToInt(FinishedQuiz::getScore).sum(),
                finished.stream().mapToInt(FinishedQuiz::getTotal).sum(),
                finished.stream().limit(SHOWN_QUIZZES)
                        .map(q -> new ProgressDtos.QuizResult(q.getId(), q.getSubject(), q.getGrade(),
                                q.getChapter(), q.getTopic(), q.getScore(), q.getTotal(), q.getFinishedAt()))
                        .toList(),
                quizService.topicsSince(studentId, since));
    }

    private ProgressDtos.Tutor tutor(UUID studentId, LocalDate from, Instant since) {
        List<ProgressDtos.TutorDay> days = tutorActivity
                .findByUser_IdAndDayGreaterThanEqualOrderByDay(studentId, from).stream()
                .map(a -> new ProgressDtos.TutorDay(a.getDay(), a.getQuestions()))
                .toList();
        return new ProgressDtos.Tutor(
                days.stream().mapToInt(ProgressDtos.TutorDay::questions).sum(),
                days,
                tutorTurns.findByUser_IdAndCreatedAtGreaterThanEqualOrderByIdDesc(
                                studentId, since, Limit.of(SHOWN_QUESTIONS)).stream()
                        .map(t -> new ProgressDtos.TutorQuestion(t.getQuestion(), t.getCreatedAt()))
                        .toList());
    }

    private ProgressDtos.Feedback feedback(UUID studentId, Instant since) {
        List<ClassFeedback> rated = feedback.findForStudent(studentId, since);
        return new ProgressDtos.Feedback(
                rated.size(),
                rated.isEmpty() ? null : averages(rated.stream().map(ClassFeedback::getRatings).toList()),
                rated.stream().limit(SHOWN_CLASSES)
                        .map(f -> new ProgressDtos.ClassResult(
                                PersonName.of(f.getBooking().getMentor().getUser(), "Mentor"),
                                FeedbackDtos.classTime(f.getBooking()), f.getRatings(), f.getComment()))
                        .toList());
    }

    static ProgressDtos.Averages averages(List<FeedbackDtos.Ratings> all) {
        double attention = average(all, FeedbackDtos.Ratings::attention);
        double understanding = average(all, FeedbackDtos.Ratings::understanding);
        double participation = average(all, FeedbackDtos.Ratings::participation);
        double homework = average(all, FeedbackDtos.Ratings::homework);
        double punctuality = average(all, FeedbackDtos.Ratings::punctuality);
        return new ProgressDtos.Averages(
                (attention + understanding + participation + homework + punctuality) / 5,
                attention, understanding, participation, homework, punctuality);
    }

    private static double average(List<FeedbackDtos.Ratings> all, ToIntFunction<FeedbackDtos.Ratings> point) {
        return all.stream().mapToInt(point).average().orElseThrow();
    }
}
