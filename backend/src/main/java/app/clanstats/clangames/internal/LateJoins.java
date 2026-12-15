package app.clanstats.clangames.internal;

import app.clanstats.clangames.ClanGamesQueries.LateJoinView;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Describes a player's join after the start of an event, as shown next to their result. */
final class LateJoins {

    private static final long DAY_SECONDS = Duration.ofDays(1).toSeconds();

    private LateJoins() {}

    /**
     * The late join of a player, or null if they were a member at the start, their membership at the
     * start is unknown, or they joined outside the event.
     *
     * @param memberAtStart whether the player was a member when the event started; true if unknown
     * @param joinedAt when the player first joined the clan after the start, or null
     */
    static @Nullable LateJoinView of(Instant start, Instant end, boolean memberAtStart, @Nullable Instant joinedAt) {
        if (memberAtStart || joinedAt == null || !joinedAt.isAfter(start) || joinedAt.isAfter(end)) {
            return null;
        }
        long lastDay = Math.max(1, (Duration.between(start, end).toSeconds() + DAY_SECONDS - 1) / DAY_SECONDS);
        long day = Math.min(lastDay, Duration.between(start, joinedAt).toSeconds() / DAY_SECONDS + 1);
        return new LateJoinView(joinedAt, (int) day, Duration.between(joinedAt, end));
    }
}
