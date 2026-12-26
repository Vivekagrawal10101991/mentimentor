package com.mentormarketplace.progress;

import com.mentormarketplace.booking.model.Booking;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

public final class FeedbackDtos {

    private FeedbackDtos() {}

    public record Ratings(
            @Min(1) @Max(5) int attention,
            @Min(1) @Max(5) int understanding,
            @Min(1) @Max(5) int participation,
            @Min(1) @Max(5) int homework,
            @Min(1) @Max(5) int punctuality
    ) {}

    public record RateRequest(@NotNull @Valid Ratings ratings, @Size(max = 1000) String comment) {}

    public record Overview(List<ClassToRate> toRate, List<Given> given) {}

    public record ClassToRate(UUID bookingId, String studentName, Instant classTime) {}

    /** @param editable whether the mentor can still change it */
    public record Given(
            UUID bookingId, String studentName, Instant classTime, Ratings ratings, String comment,
            boolean editable) {}

    static Instant classTime(Booking booking) {
        return Stream.of(booking.getStartTime(), booking.getScheduledTime())
                .filter(t -> t != null)
                .findFirst()
                .orElse(booking.getCreatedAt());
    }
}
