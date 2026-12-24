package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.internal.EventSync.ConfiguredEvent;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClanGamesScheduleTest {

    private static final ClanGamesSchedule SCHEDULE = new ClanGamesSchedule(22, 28, LocalTime.of(8, 0), 10_000);
    private static final Instant START = Instant.parse("2026-12-22T08:00:00Z");
    private static final ConfiguredEvent DECEMBER = event("2026-12-22T08:00:00Z", "2026-12-28T08:00:00Z");
    private static final ConfiguredEvent JANUARY = event("2027-01-22T08:00:00Z", "2027-01-28T08:00:00Z");
    private static final ConfiguredEvent FEBRUARY = event("2027-02-22T08:00:00Z", "2027-02-28T08:00:00Z");

    private static ConfiguredEvent event(String start, String end) {
        return new ConfiguredEvent(Instant.parse(start), Instant.parse(end), 10_000);
    }

    @Test
    void next_beforeTheStart_isTheEventOfThisMonth() {
        assertThat(SCHEDULE.next(START.minusSeconds(1), List.of())).isEqualTo(DECEMBER);
    }

    @Test
    void next_onceTheEventHasStarted_isTheEventOfTheNextMonth() {
        assertThat(SCHEDULE.next(START, List.of())).isEqualTo(JANUARY);
    }

    @Test
    void next_skipsAMonthWithAnotherEvent() {
        var early = event("2027-01-10T08:00:00Z", "2027-01-16T08:00:00Z");

        assertThat(SCHEDULE.next(START, List.of(early))).isEqualTo(FEBRUARY);
    }

    @Test
    void next_skipsAnEventThatWouldOverlapOneOfAnEarlierMonth() {
        var late = event("2026-12-30T08:00:00Z", "2027-01-22T08:00:01Z");

        assertThat(SCHEDULE.next(START, List.of(late))).isEqualTo(FEBRUARY);
    }

    @Test
    void next_followsAnEventOfTheMonthBeforeThatEndsWhenItStarts() {
        var late = event("2026-12-30T08:00:00Z", "2027-01-22T08:00:00Z");

        assertThat(SCHEDULE.next(START, List.of(late))).isEqualTo(JANUARY);
    }

    @Test
    void next_usesTheConfiguredDaysTimeAndCap() {
        var schedule = new ClanGamesSchedule(1, 7, LocalTime.of(10, 30), 4_000);

        assertThat(schedule.next(START, List.of()))
                .isEqualTo(new ConfiguredEvent(
                        Instant.parse("2027-01-01T10:30:00Z"), Instant.parse("2027-01-07T10:30:00Z"), 4_000));
    }
}
