package app.clanstats.collector.jobs;

import app.clanstats.coc.WarState;
import app.clanstats.collector.CollectionCalendar;
import app.clanstats.collector.TimeWindow;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Decides when a target is fetched next after a successful fetch. Regular fetches follow fixed
 * intervals and never happen before the API's cached response expires; fetches at game events
 * (start and end of intensive periods, war start and end) take precedence.
 */
final class SchedulingPolicy {

    /** A Clan War League lasts about ten days from its first preparation day. */
    private static final Duration FINISHED_LEAGUE_WAR = Duration.ofDays(10);

    private final CollectorProperties properties;
    private final CollectionCalendar calendar;

    SchedulingPolicy(CollectorProperties properties, CollectionCalendar calendar) {
        this.properties = properties;
        this.calendar = calendar;
    }

    Instant nextClanFetch(Instant now, @Nullable Instant expiresAt) {
        return notBeforeExpiry(now.plus(properties.clanInterval()), expiresAt);
    }

    Instant nextPlayerFetch(Instant now, @Nullable Instant expiresAt) {
        Duration margin = properties.boundaryMargin();
        var windows = calendar.intensiveWindows(now.minus(margin), now.plus(properties.playerInterval()));
        boolean intensive = windows.stream().anyMatch(window -> window.contains(now));
        Duration interval = intensive ? properties.playerIntensiveInterval() : properties.playerInterval();
        Instant next = notBeforeExpiry(now.plus(interval), expiresAt);
        for (TimeWindow window : windows) {
            next = earliest(next, beforeStart(window, now, margin));
            next = earliest(next, afterEnd(window, now, margin));
        }
        return next;
    }

    Instant nextWarFetch(Instant now, WarStatus war, @Nullable Instant expiresAt) {
        return switch (war.state()) {
            case IN_WAR -> earliest(regular(now, properties.warInterval(), expiresAt), justAfter(war.endTime(), now));
            case PREPARATION ->
                earliest(regular(now, properties.warIdleInterval(), expiresAt), justAfter(war.startTime(), now));
            case NOT_IN_WAR, ENDED, UNKNOWN -> regular(now, properties.warIdleInterval(), expiresAt);
        };
    }

    /**
     * The next fetch of a clan's Raid Weekends: regularly while one is ongoing and right after it
     * ends, rarely between weekends.
     */
    Instant nextRaidFetch(Instant now, RaidStatus raids, @Nullable Instant expiresAt) {
        if (!raids.ongoing()) {
            return regular(now, properties.raidIdleInterval(), expiresAt);
        }
        return earliest(regular(now, properties.raidInterval(), expiresAt), justAfter(raids.endTime(), now));
    }

    /**
     * The next fetch of a Clan War League group: while the league runs, often enough to see the war
     * tags of a new round during its preparation day; otherwise rarely, to notice the next league.
     */
    Instant nextLeagueGroupFetch(Instant now, WarState state, @Nullable Instant expiresAt) {
        return switch (state) {
            case PREPARATION, IN_WAR -> regular(now, properties.warIdleInterval(), expiresAt);
            case NOT_IN_WAR, ENDED, UNKNOWN -> regular(now, properties.unavailableDelay(), expiresAt);
        };
    }

    /**
     * The next fetch of a Clan War League war that has ended or in which no tracked clan takes part:
     * after the league is over, when the job has usually expired because no group lists it anymore.
     */
    Instant afterLeagueWar(Instant now) {
        return now.plus(FINISHED_LEAGUE_WAR);
    }

    private Instant regular(Instant now, Duration interval, @Nullable Instant expiresAt) {
        return notBeforeExpiry(now.plus(interval), expiresAt);
    }

    /** The fetch right after a war event; if it has already passed, the next retry. */
    private @Nullable Instant justAfter(@Nullable Instant event, Instant now) {
        if (event == null) {
            return null;
        }
        Instant fetch = event.plus(properties.warEndDelay());
        return fetch.isAfter(now) ? fetch : now.plus(properties.warEndDelay());
    }

    /** The baseline fetch before a period: the margin before its start, or its start if that is closer. */
    private static @Nullable Instant beforeStart(TimeWindow window, Instant now, Duration margin) {
        if (!window.start().isAfter(now)) {
            return null;
        }
        Instant beforeStart = window.start().minus(margin);
        return beforeStart.isAfter(now) ? beforeStart : window.start();
    }

    /** The final fetch the margin after a period ended. */
    private static @Nullable Instant afterEnd(TimeWindow window, Instant now, Duration margin) {
        Instant afterEnd = window.end().plus(margin);
        return afterEnd.isAfter(now) ? afterEnd : null;
    }

    private static Instant notBeforeExpiry(Instant next, @Nullable Instant expiresAt) {
        return expiresAt != null && expiresAt.isAfter(next) ? expiresAt : next;
    }

    private static Instant earliest(Instant a, @Nullable Instant b) {
        return b != null && b.isBefore(a) ? b : a;
    }
}
