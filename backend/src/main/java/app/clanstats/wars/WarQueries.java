package app.clanstats.wars;

import app.clanstats.coc.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Read access to clan wars for the HTTP API. Lists are newest first. */
public interface WarQueries {

    /** Regular wars and Clan War League wars. */
    enum WarType {
        REGULAR,
        LEAGUE
    }

    /** The league season (a calendar month) and round of a Clan War League war. */
    record LeagueRoundView(YearMonth season, int round) {}

    record TeamView(Tag tag, String name, @Nullable String badgeUrl, int stars, BigDecimal destruction) {}

    /**
     * A war from the perspective of a tracked clan.
     *
     * @param state {@code preparation}, {@code in_war} or {@code ended}
     * @param result {@code win}, {@code lose} or {@code tie}; null while the war is not over or if its
     *     end was not observed
     * @param league season and round of a Clan War League war; null for a regular war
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
            TeamView opponent,
            @Nullable LeagueRoundView league) {}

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

    /**
     * A clan's Clan War League season.
     *
     * @param state of the league group: {@code preparation}, {@code in_war} or {@code ended}
     * @param wars stored league wars of the clan
     * @param attacks attacks of the clan's members
     * @param missedAttacks attacks the clan's participants did not use in ended wars
     */
    record LeagueSeasonView(
            YearMonth season,
            String state,
            int wars,
            int wins,
            int losses,
            int ties,
            int stars,
            int attacks,
            int missedAttacks) {}

    /**
     * A member's attacks in one league season, counted over the wars they took part in.
     *
     * @param missedAttacks attacks not used in ended wars
     * @param destruction sum of the destruction of their attacks
     */
    record LeagueMemberView(
            Tag tag, String name, int wars, int attacks, int missedAttacks, int stars, BigDecimal destruction) {}

    /** A league season with its wars in round order and its members, best first. */
    record LeagueSeasonDetailsView(LeagueSeasonView season, List<WarView> wars, List<LeagueMemberView> members) {}

    /**
     * The clan's wars of the type (all if null) prepared before {@code preparedBefore} (all if null),
     * at most {@code limit}.
     */
    List<WarView> clanWars(Tag clanTag, int limit, @Nullable Instant preparedBefore, @Nullable WarType type);

    /** The clan's Clan War League seasons, newest first. */
    List<LeagueSeasonView> leagueSeasons(Tag clanTag);

    Optional<LeagueSeasonDetailsView> leagueSeason(Tag clanTag, YearMonth season);

    Optional<WarDetailsView> war(Tag clanTag, Instant preparationStartTime);

    List<PlayerWarView> playerWars(Tag playerTag, int limit, @Nullable Instant preparedBefore);
}
