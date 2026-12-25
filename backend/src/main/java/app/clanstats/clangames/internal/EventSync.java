package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Synchronizes configured Clan Games events into {@code clan_games_events}. Events are matched by
 * their start. Upcoming events take the configured end and point cap; events that have started keep
 * the rules they were played with. Stored events missing from the configuration stay, unless they
 * are upcoming and a configured event takes their place.
 */
final class EventSync {

    record ConfiguredEvent(Instant start, Instant end, int pointsCap) {

        /** Whether both events start in the same month (UTC) or overlap; only one of them can take place. */
        boolean sharesPeriodWith(ConfiguredEvent other) {
            return month(start).equals(month(other.start)) || (start.isBefore(other.end) && other.start.isBefore(end));
        }

        private static YearMonth month(Instant instant) {
            return YearMonth.from(instant.atOffset(ZoneOffset.UTC));
        }
    }

    /**
     * @param toRemove upcoming events whose place a configured event takes
     * @param conflicts configured events that differ from a started event and are therefore ignored
     */
    record Plan(
            List<Event> toRemove, List<ConfiguredEvent> toAdd, List<Event> toUpdate, List<ConfiguredEvent> conflicts) {}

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
        return new Plan(replaced(toAdd, stored, configured, now), toAdd, toUpdate, conflicts);
    }

    private static List<Event> replaced(
            List<ConfiguredEvent> added,
            Collection<Event> stored,
            Collection<ConfiguredEvent> configured,
            Instant now) {
        Set<Instant> kept = configured.stream().map(ConfiguredEvent::start).collect(Collectors.toSet());
        return stored.stream()
                .filter(event -> event.start().isAfter(now) && !kept.contains(event.start()))
                .filter(event -> added.stream().anyMatch(configuredFrom(event)::sharesPeriodWith))
                .toList();
    }

    static ConfiguredEvent configuredFrom(Event event) {
        return new ConfiguredEvent(event.start(), event.end(), event.pointsCap());
    }
}
