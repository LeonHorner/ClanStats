package app.clanstats.donations.internal;

import app.clanstats.coc.Tag;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Turns two consecutive snapshots of a clan's member counters into gains per member.
 *
 * <p>The game resets a player's counters when they change clans and for everyone at the end of a
 * season. A decrease therefore never produces a negative gain: the member counts from zero, as does
 * a member who was not in the previous snapshot. When the counters of most members who had donated
 * or received something decrease together, the season ended, and every member counts from zero.
 */
final class DonationRules {

    /** Troops donated and received in the current season, as the game reports them. */
    record Counters(int donated, int received) {

        boolean below(Counters other) {
            return donated < other.donated() || received < other.received();
        }

        boolean active() {
            return donated > 0 || received > 0;
        }
    }

    record Gain(int donated, int received) {}

    /**
     * @param gains members whose counters grew, with the growth
     * @param seasonReset whether the counters were reset for a new season
     */
    record Diff(Map<Tag, Gain> gains, boolean seasonReset) {}

    private DonationRules() {}

    /**
     * @param previous the counters of the members in the previous snapshot, or null for the first
     *     snapshot of the clan, which only sets the baseline
     */
    static Diff diff(@Nullable Map<Tag, Counters> previous, Map<Tag, Counters> current) {
        if (previous == null) {
            return new Diff(Map.of(), false);
        }
        boolean seasonReset = seasonReset(previous, current);
        Map<Tag, Gain> gains = new HashMap<>();
        current.forEach((tag, now) -> {
            Counters before = previous.get(tag);
            Gain gain = before == null || seasonReset || now.below(before)
                    ? new Gain(now.donated(), now.received())
                    : new Gain(now.donated() - before.donated(), now.received() - before.received());
            if (gain.donated() > 0 || gain.received() > 0) {
                gains.put(tag, gain);
            }
        });
        return new Diff(Map.copyOf(gains), seasonReset);
    }

    private static boolean seasonReset(Map<Tag, Counters> previous, Map<Tag, Counters> current) {
        int active = 0;
        int decreased = 0;
        for (var entry : previous.entrySet()) {
            Counters now = current.get(entry.getKey());
            if (now == null || !entry.getValue().active()) {
                continue;
            }
            active++;
            if (now.below(entry.getValue())) {
                decreased++;
            }
        }
        return decreased * 2 > active;
    }
}
