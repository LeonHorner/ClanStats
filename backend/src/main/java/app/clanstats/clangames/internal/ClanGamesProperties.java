package app.clanstats.clangames.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the Clan Games module ({@code clanstats.clan-games}).
 *
 * @param baselineWindow how long before an event a player observation still serves as exact baseline
 * @param settleWindow how long after an event observations still count as its final value
 * @param events events to store; upcoming events are updated, started ones never change
 */
@ConfigurationProperties("clanstats.clan-games")
record ClanGamesProperties(Duration baselineWindow, Duration settleWindow, List<EventProperties> events) {

    /** A Clan Games event: start and end (UTC) and the points a player can earn at most. */
    record EventProperties(Instant start, Instant end, int pointsCap) {}

    ClanGamesProperties {
        events = events == null ? List.of() : events;
    }
}
