package app.clanstats.clangames;

import app.clanstats.coc.Tag;
import java.time.Duration;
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
        IN_PROGRESS
    }

    /**
     * A player who joined the clan after the event had started: when, on which event day and how
     * much of the event was left.
     */
    record LateJoinView(Instant joinedAt, int day, Duration remaining) {}

    /**
     * A player's points compared with the target, if the clan had one for the event.
     *
     * @param points the points the player had to reach
     */
    record TargetView(int points, TargetStatus status) {}

    /**
     * A player's result in one event.
     *
     * @param pointsInAllEvents the player's points in every recorded event, in any clan
     */
    record PlayerResultView(
            Tag playerTag,
            String playerName,
            int points,
            boolean reachedCap,
            long pointsInAllEvents,
            @Nullable TargetView target,
            @Nullable LateJoinView lateJoin) {}

    /**
     * A player's result in one event.
     *
     * @param pointsPerDay empty if only the total is known, as in imported history
     */
    record PlayerSeasonView(
            EventView event,
            Tag clanTag,
            String clanName,
            int points,
            boolean reachedCap,
            @Nullable TargetView target,
            @Nullable LateJoinView lateJoin,
            List<Integer> pointsPerDay) {}

    /** An event day: day 1 starts with the event, each day lasts 24 hours or until the event ends. */
    record DayView(int day, Instant start, Instant end, long points) {}

    record PlayerDaysView(Tag playerTag, String playerName, List<Integer> pointsPerDay) {}

    /**
     * A clan's points per event day, in total and per player by points; both lists are empty if only the
     * totals are known, as in imported history.
     */
    record ClanDaysView(List<DayView> days, List<PlayerDaysView> players) {}

    List<EventView> events();

    /** The clan's events that started before {@code startedBefore} (all if null), at most {@code limit}. */
    List<ClanSeasonView> clanSeasons(Tag clanTag, int limit, @Nullable Instant startedBefore);

    /** The players' results of the clan in the event starting at {@code eventStart}, by points; empty if no such event. */
    Optional<List<PlayerResultView>> clanResults(Tag clanTag, Instant eventStart);

    /** The clan's points per day in the event starting at {@code eventStart}; empty if no such event. */
    Optional<ClanDaysView> clanDays(Tag clanTag, Instant eventStart);

    List<PlayerSeasonView> playerSeasons(Tag playerTag, int limit, @Nullable Instant startedBefore);
}
