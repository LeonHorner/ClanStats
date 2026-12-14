package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the Clan Games module ({@code clanstats.clan-games}).
 *
 * @param baselineWindow how long before an event a player observation still serves as exact baseline
 * @param settleWindow how long after an event observations still count as its final value
 * @param events events to store; upcoming events are updated, started ones never change
 * @param targets targets to store; targets that are not valid yet are updated, valid ones never change
 */
@ConfigurationProperties("clanstats.clan-games")
record ClanGamesProperties(
        Duration baselineWindow, Duration settleWindow, List<EventProperties> events, List<TargetProperties> targets) {

    /** A Clan Games event: start and end (UTC) and the points a player can earn at most. */
    record EventProperties(Instant start, Instant end, int pointsCap) {}

    /**
     * A Clan Games target.
     *
     * @param clan the clan tag, or null for the installation default
     * @param validFrom the target applies to events starting at or after this time
     * @param points the base points
     * @param townHalls points by Town Hall level, each from its level upwards
     */
    record TargetProperties(@Nullable String clan, Instant validFrom, int points, List<TownHallProperties> townHalls) {

        TargetProperties {
            townHalls = townHalls == null ? List.of() : townHalls;
            if (points < 1) {
                throw new IllegalArgumentException("A Clan Games target needs at least 1 point, got " + points);
            }
            if (townHalls.stream().map(TownHallProperties::fromLevel).distinct().count() != townHalls.size()) {
                throw new IllegalArgumentException("A Clan Games target lists a Town Hall level twice");
            }
        }

        Target toTarget() {
            return new Target(
                    clan == null ? null : Tag.parse(clan),
                    validFrom,
                    points,
                    townHalls.stream()
                            .map(entry -> new TownHallPoints(entry.fromLevel(), entry.points()))
                            .toList());
        }
    }

    /** Points for players from Town Hall {@code fromLevel} upwards. */
    record TownHallProperties(int fromLevel, int points) {

        TownHallProperties {
            if (fromLevel < 1 || points < 1) {
                throw new IllegalArgumentException(
                        "Town Hall targets need a level and points of at least 1, got level %d and %d points"
                                .formatted(fromLevel, points));
            }
        }
    }

    ClanGamesProperties {
        events = events == null ? List.of() : events;
        targets = targets == null ? List.of() : targets;
    }
}
