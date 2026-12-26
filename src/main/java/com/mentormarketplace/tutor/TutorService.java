package com.mentormarketplace.tutor;

import com.mentormarketplace.user.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TutorService {

    private static final Logger log = LoggerFactory.getLogger(TutorService.class);

    private static final int SHOWN_TURNS = 50;
    private static final int MIN_CONTEXT_TURNS = 5;
    /** Old turns drop out in steps, so most requests repeat the previous prefix and are cheaper. */
    private static final int CONTEXT_STEP = 5;

    private final TutorProperties properties;
    private final TutorAccessService accessService;
    private final TutorDailyQuota quota;
    private final TutorTurnRepository turnRepository;
    private final UserRepository userRepository;
    private final TutorAssistant assistant;
    private final TutorActivityRepository activity;

    public TutorService(
            TutorProperties properties,
            TutorAccessService accessService,
            TutorDailyQuota quota,
            TutorTurnRepository turnRepository,
            UserRepository userRepository,
            TutorAssistant assistant,
            TutorActivityRepository activity
    ) {
        this.properties = properties;
        this.accessService = accessService;
        this.quota = quota;
        this.turnRepository = turnRepository;
        this.userRepository = userRepository;
        this.assistant = assistant;
        this.activity = activity;
    }

    public TutorDtos.Access access(UUID userId) {
        Instant until = accessService.accessUntil(userId, Instant.now()).orElse(null);
        return new TutorDtos.Access(
                properties.isConfigured(),
                until != null,
                until,
                properties.dailyQuestionLimit(),
                quota.remaining(userId)
        );
    }

    public List<TutorDtos.Turn> history(UUID userId) {
        return latest(userId, SHOWN_TURNS).stream().map(TutorDtos.Turn::from).toList();
    }

    public void clear(UUID userId) {
        turnRepository.deleteAllForUser(userId);
    }

    /** Not transactional on purpose: the AI call can take a while and must not hold a database connection. */
    public TutorDtos.Answer ask(UUID userId, String question) {
        if (accessService.accessUntil(userId, Instant.now()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The AI tutor opens when you book and pay for a class on Mentimentor.");
        }
        if (!properties.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The AI tutor is not switched on yet.");
        }
        String reservation = quota.take(userId);
        if (reservation == null) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "You have used all your AI tutor questions for today. They reset at midnight.");
        }
        try {
            String text = question.strip();
            String answer = assistant.answer(context(userId), text);
            TutorTurn saved = turnRepository.save(
                    new TutorTurn(userRepository.getReferenceById(userId), text, answer));
            activity.addQuestion(userId, LocalDate.now(TutorDailyQuota.INDIA));
            return new TutorDtos.Answer(TutorDtos.Turn.from(saved), quota.remaining(userId));
        } catch (RuntimeException e) {
            quota.giveBack(reservation);
            if (e instanceof TutorUnavailableException) {
                log.error("AI tutor could not answer", e);
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "The AI tutor could not answer just now. Please try again in a minute.");
            }
            throw e;
        }
    }

    private List<TutorTurn> context(UUID userId) {
        long total = turnRepository.countByUser_Id(userId);
        int wanted = total <= MIN_CONTEXT_TURNS
                ? (int) total
                : MIN_CONTEXT_TURNS + (int) (total % CONTEXT_STEP);
        return wanted == 0 ? List.of() : latest(userId, wanted);
    }

    private List<TutorTurn> latest(UUID userId, int count) {
        return turnRepository.findByUser_IdOrderByIdDesc(userId, Limit.of(count)).reversed();
    }
}
