package app.clanstats.clangames.internal;

import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Synchronizes configured Clan Games targets into {@code clan_games_targets}. Targets are matched by
 * clan and {@code validFrom}. Targets that are not valid yet take the configured points; valid ones
 * keep the points events were judged by, and stored targets missing from the configuration stay.
 */
final class TargetSync {

    record StoredTarget(long id, Target target) {}

    /** @param conflicts configured targets that differ from a valid stored target and are therefore ignored */
    record Plan(List<Target> toAdd, List<StoredTarget> toUpdate, List<Target> conflicts) {}

    private record Key(Optional<Tag> clan, Instant validFrom) {
        static Key of(Target target) {
            return new Key(Optional.ofNullable(target.clan()), target.validFrom());
        }
    }

    private TargetSync() {}

    static Plan plan(Collection<Target> configured, Collection<StoredTarget> stored, Instant now) {
        Map<Key, StoredTarget> byKey =
                stored.stream().collect(Collectors.toMap(s -> Key.of(s.target()), Function.identity()));
        List<Target> toAdd = new ArrayList<>();
        List<StoredTarget> toUpdate = new ArrayList<>();
        List<Target> conflicts = new ArrayList<>();
        for (Target target : configured) {
            StoredTarget existing = byKey.get(Key.of(target));
            if (existing == null) {
                toAdd.add(target);
            } else if (!existing.target().equals(target)) {
                if (target.validFrom().isAfter(now)) {
                    toUpdate.add(new StoredTarget(existing.id(), target));
                } else {
                    conflicts.add(target);
                }
            }
        }
        return new Plan(toAdd, toUpdate, conflicts);
    }
}
