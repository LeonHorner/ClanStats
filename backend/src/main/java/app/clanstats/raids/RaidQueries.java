package app.clanstats.raids;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to Raid Weekends for the HTTP API. Lists are newest first. */
public interface RaidQueries {

    /**
     * A clan's Raid Weekend.
     *
     * @param state {@code ongoing} or {@code ended}
     * @param offensiveReward capital gold medals for attacking; null while the weekend is ongoing
     * @param defensiveReward capital gold medals for defending; null while the weekend is ongoing
     * @param attackers members who attacked
     * @param unusedAttacks attacks of the clan's members that are still open (ongoing) or were left
     *     unused (ended), including members who did not attack
     */
    record WeekendView(
            Instant startTime,
            Instant endTime,
            String state,
            int capitalTotalLoot,
            int raidsCompleted,
            int totalAttacks,
            int enemyDistrictsDestroyed,
            @Nullable Integer offensiveReward,
            @Nullable Integer defensiveReward,
            int attackers,
            int unusedAttacks) {}

    /**
     * A member's Raid Weekend. Members who did not attack have no attacks and their full limit unused.
     *
     * @param attackLimit attacks available, including bonus attacks
     */
    record MemberView(Tag tag, String name, int attacks, int attackLimit, int unusedAttacks, int capitalLoot) {}

    /** A weekend with its members, most capital gold first. */
    record WeekendDetailsView(WeekendView weekend, List<MemberView> members) {}

    /** The clan's weekends started before {@code startedBefore} (all if null), at most {@code limit}. */
    List<WeekendView> clanWeekends(Tag clanTag, int limit, @Nullable Instant startedBefore);

    Optional<WeekendDetailsView> weekend(Tag clanTag, Instant startTime);
}
