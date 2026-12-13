package app.clanstats.collector;

import java.time.Instant;

/** A half-open time range {@code [start, end)}. */
public record TimeWindow(Instant start, Instant end) {

    public TimeWindow {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("A time window must end after it starts");
        }
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }
}
