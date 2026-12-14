package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Splits a player's Clan Games points into event days. Day 1 starts with the event; each day lasts
 * 24 hours, and a shorter rest at the end is a day of its own. Points count for the day of the
 * observation that first shows them; observations after the end count for the last day, because no
 * points can be earned after it. The counter only grows, so the highest value observed before the
 * end of a day is the player's state at that time, whatever the order of the observations.
 */
final class DailyPoints {

    private static final Duration DAY = Duration.ofDays(1);

    private DailyPoints() {}

    /** Points per event day; the days add up to the player's event result, including the cap. */
    static List<Integer> of(Event event, long baseline, Collection<Observation> observations) {
        int days = days(event);
        List<Integer> points = new ArrayList<>(days);
        int previous = 0;
        for (int day = 1; day <= days; day++) {
            Instant dayEnd = day == days ? Instant.MAX : event.start().plus(DAY.multipliedBy(day));
            int cumulative = cumulative(event, baseline, observations, dayEnd);
            points.add(cumulative - previous);
            previous = cumulative;
        }
        return points;
    }

    static int days(Event event) {
        Duration length = Duration.between(event.start(), event.end());
        long full = length.dividedBy(DAY);
        return (int) (length.equals(DAY.multipliedBy(full)) ? full : full + 1);
    }

    private static int cumulative(Event event, long baseline, Collection<Observation> observations, Instant before) {
        long highest = observations.stream()
                .filter(observation -> observation.at().isBefore(before))
                .mapToLong(Observation::value)
                .max()
                .orElse(baseline);
        return (int) Math.min(Math.max(highest - baseline, 0), event.pointsCap());
    }
}
