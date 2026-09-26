package com.mentormarketplace.admin.ops.support;

import com.mentormarketplace.common.exception.BadRequestException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AdminDateRangeResolver {

    private final Clock clock;

    public AdminDateRangeResolver(Clock clock) {
        this.clock = clock;
    }

    public record DateRange(String key, Instant from, Instant toExclusive, List<String> labels) {
    }

    public DateRange resolve(String range, Instant from, Instant to) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        String key = range == null || range.isBlank() ? "30d" : range.trim().toLowerCase();

        Instant start;
        Instant endExclusive;
        switch (key) {
            case "today" -> {
                start = today.atStartOfDay().toInstant(ZoneOffset.UTC);
                endExclusive = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            case "7d" -> {
                start = today.minusDays(6).atStartOfDay().toInstant(ZoneOffset.UTC);
                endExclusive = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            case "90d" -> {
                start = today.minusDays(89).atStartOfDay().toInstant(ZoneOffset.UTC);
                endExclusive = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            case "custom" -> {
                if (from == null || to == null) {
                    throw new BadRequestException("custom range requires from and to");
                }
                if (!to.isAfter(from)) {
                    throw new BadRequestException("to must be after from");
                }
                start = from;
                endExclusive = to;
            }
            case "30d" -> {
                start = today.minusDays(29).atStartOfDay().toInstant(ZoneOffset.UTC);
                endExclusive = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            }
            default -> throw new BadRequestException("range must be today|7d|30d|90d|custom");
        }

        List<String> labels = buildLabels(start, endExclusive);
        return new DateRange(key, start, endExclusive, labels);
    }

    private static List<String> buildLabels(Instant from, Instant toExclusive) {
        LocalDate start = LocalDate.ofInstant(from, ZoneOffset.UTC);
        LocalDate end = LocalDate.ofInstant(toExclusive.minusMillis(1), ZoneOffset.UTC);
        List<String> labels = new ArrayList<>();
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > 120) {
            // Cap label density for very wide custom ranges — weekly buckets.
            LocalDate cursor = start;
            while (!cursor.isAfter(end)) {
                labels.add(cursor.toString());
                cursor = cursor.plusDays(7);
            }
            if (!labels.get(labels.size() - 1).equals(end.toString())) {
                labels.add(end.toString());
            }
            return labels;
        }
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            labels.add(cursor.toString());
            cursor = cursor.plusDays(1);
        }
        return labels;
    }

    public Instant startOfDay(LocalDate date) {
        return date.atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    public Instant endOfDayExclusive(LocalDate date) {
        return date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }
}
