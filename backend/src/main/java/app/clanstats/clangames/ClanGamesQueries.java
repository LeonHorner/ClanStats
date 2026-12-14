package app.clanstats.clangames;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to Clan Games events and results for the HTTP API. Lists are newest first. */
public interface ClanGamesQueries {

    record EventView(Instant start, Instant end, int pointsCap) {}

    /**
     * A clan's totals in one event.
     *
     * @param participants players who earned at least one point
     */
    record ClanSeasonView(EventView event, long totalPoints, int participants, int playersAtCap) {}

    /** How a player's points compare with the clan's target in an event. */
    enum TargetStatus {
        REACHED,
        /** The event is over and the player stayed below the target. */
        MISSED,
        /** The event is still running and the player is below the target. */
        IN_PROGRESS,
        /** The player joined the clan after the event started and is below the target. */
        JOINED_LATE
    }

    /**
     * A player's points compared with the target, if the clan had one for the event.
     *
     * @param points the points the player had to reach
     */
    record TargetView(int points, TargetStatus status) {}

    record PlayerResultView(
            Tag playerTag,
            String playerName,
            int points,
            boolean reachedCap,
            @Nullable TargetView target) {}

    record PlayerSeasonView(
            EventView event,
            Tag clanTag,
            String clanName,
            int points,
            boolean reachedCap,
            @Nullable TargetView target) {}

    List<EventView> events();

    /** The clan's events that started before {@code startedBefore} (all if null), at most {@code limit}. */
    List<ClanSeasonView> clanSeasons(Tag clanTag, int limit, @Nullable Instant startedBefore);

    /** The players' results of the clan in the event starting at {@code eventStart}, by points; empty if no such event. */
    Optional<List<PlayerResultView>> clanResults(Tag clanTag, Instant eventStart);

    List<PlayerSeasonView> playerSeasons(Tag playerTag, int limit, @Nullable Instant startedBefore);
}
