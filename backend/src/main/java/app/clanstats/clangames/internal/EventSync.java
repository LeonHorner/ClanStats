package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Synchronizes configured Clan Games events into {@code clan_games_events}. Events are matched by
 * their start. Upcoming events take the configured end and point cap; events that have started keep
 * the rules they were played with, and stored events missing from the configuration stay.
 */
final class EventSync {

    record ConfiguredEvent(Instant start, Instant end, int pointsCap) {}

    /**
     * @param conflicts configured events that differ from a started event and are therefore ignored
     */
    record Plan(List<ConfiguredEvent> toAdd, List<Event> toUpdate, List<ConfiguredEvent> conflicts) {}

    private EventSync() {}

    static Plan plan(Collection<ConfiguredEvent> configured, Collection<Event> stored, Instant now) {
        Map<Instant, Event> byStart = stored.stream().collect(Collectors.toMap(Event::start, Function.identity()));
        List<ConfiguredEvent> toAdd = new ArrayList<>();
        List<Event> toUpdate = new ArrayList<>();
        List<ConfiguredEvent> conflicts = new ArrayList<>();
        for (ConfiguredEvent event : configured) {
            Event existing = byStart.get(event.start());
            if (existing == null) {
                toAdd.add(event);
            } else if (!existing.end().equals(event.end()) || existing.pointsCap() != event.pointsCap()) {
                if (existing.start().isAfter(now)) {
                    toUpdate.add(new Event(existing.id(), existing.start(), event.end(), event.pointsCap()));
                } else {
                    conflicts.add(event);
                }
            }
        }
        return new Plan(toAdd, toUpdate, conflicts);
    }
}
