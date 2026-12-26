package com.mentormarketplace.tutor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class TutorDtos {

    private TutorDtos() {}

    /**
     * @param available false until the site owner has set up the AI provider
     * @param unlocked  whether this student has paid classes that include the tutor
     */
    public record Access(
            boolean available,
            boolean unlocked,
            Instant accessUntil,
            int dailyLimit,
            int remainingToday
    ) {}

    public record Question(
            @NotBlank(message = "Type a question first")
            @Size(max = 2000, message = "Keep your question under 2000 characters")
            String question
    ) {}

    public record Turn(Long id, String question, String answer, Instant createdAt) {
        static Turn from(TutorTurn turn) {
            return new Turn(turn.getId(), turn.getQuestion(), turn.getAnswer(), turn.getCreatedAt());
        }
    }

    public record Answer(Turn turn, int remainingToday) {}
}
