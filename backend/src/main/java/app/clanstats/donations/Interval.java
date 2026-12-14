package app.clanstats.donations;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Buckets of a history, aligned in UTC; weeks start on Monday. */
public enum Interval {
    HOUR(48),
    DAY(30),
    WEEK(26),
    MONTH(12);

    private final int defaultBuckets;

    Interval(int defaultBuckets) {
        this.defaultBuckets = defaultBuckets;
    }

    /** The start of the bucket that contains {@code at}. */
    public Instant start(Instant at) {
        ZonedDateTime time = at.atZone(ZoneOffset.UTC);
        ZonedDateTime start = switch (this) {
            case HOUR -> time.truncatedTo(ChronoUnit.HOURS);
            case DAY -> time.truncatedTo(ChronoUnit.DAYS);
            case WEEK -> time.truncatedTo(ChronoUnit.DAYS).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> time.truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1);
        };
        return start.toInstant();
    }

    /** The start of a default period: 48 hours, 30 days, 26 weeks or 12 months up to the current bucket. */
    public Instant defaultFrom(Instant to) {
        ZonedDateTime current = start(to).atZone(ZoneOffset.UTC);
        int back = defaultBuckets - 1;
        ZonedDateTime from = switch (this) {
            case HOUR -> current.minusHours(back);
            case DAY -> current.minusDays(back);
            case WEEK -> current.minusWeeks(back);
            case MONTH -> current.minusMonths(back);
        };
        return from.toInstant();
    }

    /** The interval with the given lower-case name, as used in the API. */
    public static Optional<Interval> parse(String value) {
        return Arrays.stream(values())
                .filter(interval -> interval.apiName().equals(value))
                .findFirst();
    }

    public String apiName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The start of the bucket after the one starting at {@code start}. */
    public Instant next(Instant start) {
        ZonedDateTime time = start.atZone(ZoneOffset.UTC);
        ZonedDateTime next = switch (this) {
            case HOUR -> time.plusHours(1);
            case DAY -> time.plusDays(1);
            case WEEK -> time.plusWeeks(1);
            case MONTH -> time.plusMonths(1);
        };
        return next.toInstant();
    }

    /**
     * The starts of the buckets that overlap {@code [from, to)}; the first and last bucket may be
     * partial.
     *
     * @throws IllegalArgumentException if there would be more than {@code limit} buckets
     */
    public List<Instant> starts(Instant from, Instant to, int limit) {
        List<Instant> starts = new ArrayList<>();
        for (Instant start = start(from); start.isBefore(to); start = next(start)) {
            if (starts.size() == limit) {
                throw new IllegalArgumentException(
                        "The period has more than %d buckets of one %s".formatted(limit, apiName()));
            }
            starts.add(start);
        }
        return starts;
    }
}
