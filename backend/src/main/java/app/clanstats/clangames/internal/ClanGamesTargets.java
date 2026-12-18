package app.clanstats.clangames.internal;

import app.clanstats.clangames.ClanGamesQueries.TargetStatus;
import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Clan Games targets: the minimum points a clan expects from each member in an event.
 *
 * <p>A target applies to events that start at or after its {@code validFrom}, until a later target
 * of the same scope replaces it, so past events keep the target that applied to them. A clan's own
 * target takes precedence over the installation default.
 */
final class ClanGamesTargets {

    /** Points that apply to players from Town Hall {@code fromLevel} upwards, up to the next entry. */
    record TownHallPoints(int fromLevel, int points) {}

    /**
     * A target.
     *
     * @param clan the clan the target belongs to, or null for the installation default
     * @param points the base points, for players below every Town Hall entry or of unknown level
     */
    record Target(@Nullable Tag clan, Instant validFrom, int points, List<TownHallPoints> townHalls) {

        Target {
            townHalls = townHalls.stream()
                    .sorted(Comparator.comparingInt(TownHallPoints::fromLevel))
                    .toList();
        }

        /** The points a player of the given Town Hall level must reach; the base points if the level is unknown. */
        int pointsFor(@Nullable Integer townHallLevel) {
            int result = points;
            if (townHallLevel == null) {
                return result;
            }
            for (TownHallPoints entry : townHalls) {
                if (entry.fromLevel() <= townHallLevel) {
                    result = entry.points();
                }
            }
            return result;
        }

        int maxPoints() {
            return Stream.concat(Stream.of(points), townHalls.stream().map(TownHallPoints::points))
                    .max(Integer::compare)
                    .orElse(points);
        }
    }

    private final List<Target> targets;

    ClanGamesTargets(Collection<Target> targets) {
        this.targets = List.copyOf(targets);
    }

    /** The target for the clan's members in the event starting at {@code eventStart}, if any. */
    Optional<Target> applicable(Tag clan, Instant eventStart) {
        return latest(target -> clan.equals(target.clan()), eventStart).or(() -> latestDefault(eventStart));
    }

    /** The latest target for clans without a target of their own. */
    private Optional<Target> latestDefault(Instant eventStart) {
        return latest(target -> target.clan() == null, eventStart);
    }

    private Optional<Target> latest(Predicate<Target> forClan, Instant eventStart) {
        return targets.stream()
                .filter(forClan)
                .filter(target -> !target.validFrom().isAfter(eventStart))
                .max(Comparator.comparing(Target::validFrom));
    }

    /**
     * How the points compare with the target. Joining late changes nothing: the player can still
     * earn points, and the API reports the late join separately.
     */
    static TargetStatus status(int points, int target, boolean ended) {
        if (points >= target) {
            return TargetStatus.REACHED;
        }
        return ended ? TargetStatus.MISSED : TargetStatus.IN_PROGRESS;
    }

    /** Descriptions of targets that exceed the points cap of an event they apply to. */
    List<String> violations(Collection<Event> events) {
        Set<Optional<Tag>> scopes = new LinkedHashSet<>();
        scopes.add(Optional.empty());
        targets.forEach(target -> scopes.add(Optional.ofNullable(target.clan())));
        List<String> violations = new ArrayList<>();
        for (Event event : events) {
            for (Optional<Tag> scope : scopes) {
                scope.map(clan -> applicable(clan, event.start()))
                        .orElseGet(() -> latestDefault(event.start()))
                        .filter(target -> target.maxPoints() > event.pointsCap())
                        .map(target -> describe(target, event))
                        .filter(description -> !violations.contains(description))
                        .ifPresent(violations::add);
            }
        }
        return violations;
    }

    private static String describe(Target target, Event event) {
        return "The Clan Games target valid from %s%s requires %d points, above the cap of %d of the event starting %s"
                .formatted(
                        target.validFrom(),
                        target.clan() == null ? "" : " for clan " + target.clan(),
                        target.maxPoints(),
                        event.pointsCap(),
                        event.start());
    }
}
