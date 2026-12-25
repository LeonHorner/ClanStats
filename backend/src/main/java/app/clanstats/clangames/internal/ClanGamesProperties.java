package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the Clan Games module ({@code clanstats.clan-games}).
 *
 * @param baselineWindow how long before an event a player observation still serves as exact baseline
 * @param settleWindow how long after an event observations still count as its final value
 * @param schedule the monthly events, stored without further configuration
 * @param events events to store in addition to the schedule or instead of it in their month; upcoming events are updated, started ones never change
 * @param targets targets to store; targets that are not valid yet are updated, valid ones never change
 */
@ConfigurationProperties("clanstats.clan-games")
record ClanGamesProperties(
        Duration baselineWindow,
        Duration settleWindow,
        ScheduleProperties schedule,
        List<EventProperties> events,
        List<TargetProperties> targets) {

    /** The highest Town Hall level that points per level are stored for; above every level in the game. */
    static final int MAX_TOWN_HALL_LEVEL = 30;

    /**
     * Clan Games that take place every month.
     *
     * @param startDay the day of the month on which they start
     * @param endDay the day of the same month on which they end
     * @param time the time of day (UTC) at which they start and end
     */
    record ScheduleProperties(boolean enabled, int startDay, int endDay, LocalTime time, int pointsCap) {

        ScheduleProperties {
            if (startDay < 1 || endDay > 28 || startDay >= endDay) {
                throw new IllegalArgumentException(
                        "The Clan Games schedule needs a start day before its end day, both from 1 to 28, got %d to %d"
                                .formatted(startDay, endDay));
            }
            if (pointsCap < 1) {
                throw new IllegalArgumentException(
                        "The Clan Games schedule needs a points cap of at least 1, got " + pointsCap);
            }
        }

        ClanGamesSchedule toSchedule() {
            return new ClanGamesSchedule(startDay, endDay, time, pointsCap);
        }
    }

    /** A Clan Games event: start and end (UTC) and the points a player can earn at most. */
    record EventProperties(Instant start, Instant end, int pointsCap) {}

    /**
     * A Clan Games target.
     *
     * @param clan the clan tag, or null for the installation default
     * @param validFrom the target applies to events starting at or after this time
     * @param points the points for every player, or only for those of unknown Town Hall level if the
     *     target depends on the level
     * @param pointsPerTownHallLevel points for each Town Hall level: a player of level 14 needs 14
     *     times as many; null for a target that does not depend on the level this way
     * @param townHalls points by Town Hall level, each from its level upwards
     */
    record TargetProperties(
            @Nullable String clan,
            Instant validFrom,
            int points,
            @Nullable Integer pointsPerTownHallLevel,
            List<TownHallProperties> townHalls) {

        TargetProperties {
            townHalls = townHalls == null ? List.of() : townHalls;
            if (points < 1) {
                throw new IllegalArgumentException("A Clan Games target needs at least 1 point, got " + points);
            }
            if (pointsPerTownHallLevel != null && pointsPerTownHallLevel < 1) {
                throw new IllegalArgumentException(
                        "A Clan Games target needs at least 1 point per Town Hall level, got "
                                + pointsPerTownHallLevel);
            }
            if (pointsPerTownHallLevel != null && !townHalls.isEmpty()) {
                throw new IllegalArgumentException(
                        "A Clan Games target takes points per Town Hall level or a list of levels, not both");
            }
            if (townHalls.stream().map(TownHallProperties::fromLevel).distinct().count() != townHalls.size()) {
                throw new IllegalArgumentException("A Clan Games target lists a Town Hall level twice");
            }
        }

        Target toTarget() {
            return new Target(clan == null ? null : Tag.parse(clan), validFrom, points, townHallPoints());
        }

        private List<TownHallPoints> townHallPoints() {
            Integer perLevel = pointsPerTownHallLevel;
            if (perLevel != null) {
                return IntStream.rangeClosed(1, MAX_TOWN_HALL_LEVEL)
                        .mapToObj(level -> new TownHallPoints(level, level * perLevel))
                        .toList();
            }
            return townHalls.stream()
                    .map(entry -> new TownHallPoints(entry.fromLevel(), entry.points()))
                    .toList();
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
