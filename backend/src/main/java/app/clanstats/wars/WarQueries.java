package app.clanstats.wars;

import app.clanstats.coc.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to clan wars for the HTTP API. Lists are newest first. */
public interface WarQueries {

    record TeamView(Tag tag, String name, @Nullable String badgeUrl, int stars, BigDecimal destruction) {}

    /**
     * A war from the perspective of a tracked clan.
     *
     * @param state {@code preparation}, {@code in_war} or {@code ended}
     * @param result {@code win}, {@code lose} or {@code tie}; null while the war is not over or if its
     *     end was not observed
     */
    record WarView(
            Instant preparationStartTime,
            Instant startTime,
            Instant endTime,
            String state,
            @Nullable String result,
            int teamSize,
            int attacksPerMember,
            TeamView clan,
            TeamView opponent) {}

    record AttackView(
            int order,
            Tag defenderTag,
            int stars,
            BigDecimal destruction,
            @Nullable Integer durationSeconds) {}

    /**
     * A member of one side of a war with their attacks.
     *
     * @param side {@code clan} or {@code opponent}
     */
    record ParticipantView(
            String side, Tag tag, String name, int townHallLevel, int mapPosition, List<AttackView> attacks) {}

    record WarDetailsView(WarView war, List<ParticipantView> participants) {}

    /** A war a player took part in for a tracked clan, with their attacks. */
    record PlayerWarView(WarView war, int mapPosition, List<AttackView> attacks) {}

    /** The clan's wars prepared before {@code preparedBefore} (all if null), at most {@code limit}. */
    List<WarView> clanWars(Tag clanTag, int limit, @Nullable Instant preparedBefore);

    Optional<WarDetailsView> war(Tag clanTag, Instant preparationStartTime);

    List<PlayerWarView> playerWars(Tag playerTag, int limit, @Nullable Instant preparedBefore);
}
