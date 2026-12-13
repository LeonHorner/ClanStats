package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.EventSync.ConfiguredEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventSyncTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Instant START = Instant.parse("2026-12-22T08:00:00Z");
    private static final Instant END = Instant.parse("2026-12-28T08:00:00Z");

    @Test
    void plan_addsConfiguredEventsThatAreNotStored() {
        var configured = new ConfiguredEvent(START, END, 10_000);

        var plan = EventSync.plan(List.of(configured), List.of(), NOW);

        assertThat(plan.toAdd()).containsExactly(configured);
        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).isEmpty();
    }

    @Test
    void plan_updatesUpcomingEventsWhoseRulesChanged() {
        var stored = new Event(7, START, END, 10_000);
        var configured = new ConfiguredEvent(START, END.plusSeconds(3600), 4_000);

        var plan = EventSync.plan(List.of(configured), List.of(stored), NOW);

        assertThat(plan.toUpdate()).containsExactly(new Event(7, START, END.plusSeconds(3600), 4_000));
        assertThat(plan.toAdd()).isEmpty();
    }

    @Test
    void plan_neverChangesAnEventThatHasStarted() {
        var stored = new Event(7, START, END, 10_000);
        var configured = new ConfiguredEvent(START, END, 4_000);

        var plan = EventSync.plan(List.of(configured), List.of(stored), START);

        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).containsExactly(configured);
    }

    @Test
    void plan_leavesUnchangedEventsAlone() {
        var stored = new Event(7, START, END, 10_000);

        var plan = EventSync.plan(List.of(new ConfiguredEvent(START, END, 10_000)), List.of(stored), START);

        assertThat(plan.toAdd()).isEmpty();
        assertThat(plan.toUpdate()).isEmpty();
        assertThat(plan.conflicts()).isEmpty();
    }

    @Test
    void plan_keepsStoredEventsMissingFromTheConfiguration() {
        var plan = EventSync.plan(List.of(), List.of(new Event(7, START, END, 10_000)), NOW);

        assertThat(plan.toAdd()).isEmpty();
        assertThat(plan.toUpdate()).isEmpty();
    }
}
