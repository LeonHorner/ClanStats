package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.EventSync.ConfiguredEvent;
import java.time.Instant;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.stream.Stream;

/**
 * The monthly Clan Games: every month from {@code startDay} to {@code endDay}, both at {@code time}
 * (UTC).
 */
record ClanGamesSchedule(int startDay, int endDay, LocalTime time, int pointsCap) {

    /**
     * The next event that has not started at {@code now}. Months that already have an event, and
     * events that would overlap one, are skipped. An event that is already running is never returned:
     * the points earned before its first observation would be missing.
     *
     * @param known events that take the place of the scheduled one
     */
    ConfiguredEvent next(Instant now, Collection<ConfiguredEvent> known) {
        return Stream.iterate(YearMonth.from(now.atOffset(ZoneOffset.UTC)), month -> month.plusMonths(1))
                .map(this::in)
                .filter(event -> event.start().isAfter(now))
                .filter(event -> known.stream().noneMatch(event::sharesPeriodWith))
                .findFirst()
                .orElseThrow();
    }

    private ConfiguredEvent in(YearMonth month) {
        return new ConfiguredEvent(
                month.atDay(startDay).atTime(time).toInstant(ZoneOffset.UTC),
                month.atDay(endDay).atTime(time).toInstant(ZoneOffset.UTC),
                pointsCap);
    }
}
