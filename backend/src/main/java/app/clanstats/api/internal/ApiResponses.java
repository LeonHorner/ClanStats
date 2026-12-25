package app.clanstats.api.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Response types of {@code /api/v1}. Tags are normalized ({@code #2PQ0LY}), times are UTC. */
final class ApiResponses {

    private ApiResponses() {}

    record ClanSummaryResponse(
            String tag, String name, @Nullable String badgeUrl, int memberCount, boolean tracked) {}

    record ClanResponse(
            String tag,
            String name,
            @Nullable String badgeUrl,
            int memberCount,
            boolean tracked,

            @Schema(description = "Whether the clan was tracked before and only its history is kept")
            boolean formerlyTracked,

            Instant updatedAt) {}

    record ClanMemberResponse(String tag, String name, String role, int townHallLevel, Instant joinedAt) {}

    record PlayerClanResponse(String tag, String name, String role, Instant joinedAt) {}

    record PlayerResponse(
            String tag,
            String name,
            int townHallLevel,
            @Nullable PlayerClanResponse clan,
            Instant updatedAt) {}

    record PlayerSummaryResponse(
            String tag,
            String name,

            @Schema(description = "The current clan, or null if the player is in no clan ClanStats follows") @Nullable
            PlayerSummaryClanResponse clan) {}

    record PlayerSummaryClanResponse(String tag, String name) {}

    record ClanGamesEventResponse(Instant start, Instant end, int pointsCap) {}

    record ClanGamesSeasonResponse(
            Instant start, Instant end, int pointsCap, long totalPoints, int participants, int playersAtCap) {}

    /**
     * @param target the points the player had to reach, or null if the clan had no target
     * @param targetStatus how the points compare with the target, or null if the clan had no target
     */
    record ClanGamesResultResponse(
            String tag,
            String name,
            int points,
            boolean reachedCap,

            @Schema(description = "Points of the player in every recorded event, in any clan")
            long pointsInAllEvents,

            @Nullable Integer target,

            @Schema(allowableValues = {"reached", "missed", "in_progress"}) @Nullable
            String targetStatus,

            @Schema(description = "Set if the player joined the clan after the event started") @Nullable
            ClanGamesLateJoinResponse lateJoin) {}

    /**
     * A player's join after the start of an event.
     *
     * @param day the event day of the join, from 1
     * @param remainingSeconds how much of the event was left at the join
     */
    record ClanGamesLateJoinResponse(Instant joinedAt, int day, long remainingSeconds) {}

    /**
     * @param target the points the player had to reach, or null if the clan had no target
     * @param targetStatus how the points compare with the target, or null if the clan had no target
     */
    record PlayerClanGamesSeasonResponse(
            Instant start,
            Instant end,
            int pointsCap,
            String clanTag,
            String clanName,
            int points,
            boolean reachedCap,
            @Nullable Integer target,

            @Schema(allowableValues = {"reached", "missed", "in_progress"}) @Nullable
            String targetStatus,

            @Schema(description = "Set if the player joined the clan after the event started") @Nullable
            ClanGamesLateJoinResponse lateJoin,

            @Schema(description = "Empty if only the total of the event is known")
            List<Integer> pointsPerDay) {}

    /** An event day: day 1 starts with the event, each day lasts 24 hours or until the event ends. */
    record ClanGamesDayResponse(int day, Instant start, Instant end, long points) {}

    record ClanGamesPlayerDaysResponse(String tag, String name, List<Integer> pointsPerDay) {}

    record ClanGamesDaysResponse(List<ClanGamesDayResponse> days, List<ClanGamesPlayerDaysResponse> players) {}

    record MemberDonationsResponse(String tag, String name, long donated, long received) {}

    /** Donations in the half-open period {@code [from, to)}. */
    record ClanDonationsResponse(Instant from, Instant to, List<MemberDonationsResponse> members) {}

    /** A donation season; the current season has no end. */
    record DonationSeasonResponse(Instant start, @Nullable Instant end) {}

    /** Donations on one day (UTC). */
    record DonationDayResponse(LocalDate date, long donated, long received) {}

    /** Donations in one bucket of a history, starting at {@code start}. */
    record DonationBucketResponse(Instant start, long donated, long received) {}

    /**
     * Donations per bucket; buckets are aligned in UTC (weeks start on Monday), and the first and last
     * bucket may extend beyond the period, whose gains alone count.
     */
    record DonationHistoryResponse(
            Instant from,
            Instant to,

            @Schema(allowableValues = {"hour", "day", "week", "month"})
            String interval,

            List<DonationBucketResponse> buckets) {}

    record PlayerDonationsResponse(Instant from, Instant to, List<DonationDayResponse> days) {}

    record WarTeamResponse(
            String tag, String name, @Nullable String badgeUrl, int stars, double destruction) {}

    /** Season (a calendar month, for example {@code 2026-12}) and round of a Clan War League war. */
    record WarLeagueRoundResponse(String season, int round) {}

    record WarResponse(
            Instant preparationStartTime,
            Instant startTime,
            Instant endTime,
            String state,
            @Nullable String result,
            int teamSize,
            int attacksPerMember,
            WarTeamResponse clan,
            WarTeamResponse opponent,

            @Schema(description = "Set for Clan War League wars, null for regular wars") @Nullable
            WarLeagueRoundResponse league) {}

    record WarAttackResponse(
            int order,
            String defenderTag,
            int stars,
            double destruction,
            @Nullable Integer durationSeconds) {}

    record WarParticipantResponse(
            String side,
            String tag,
            String name,
            int townHallLevel,
            int mapPosition,
            List<WarAttackResponse> attacks) {}

    record WarDetailsResponse(WarResponse war, List<WarParticipantResponse> participants) {}

    record PlayerWarResponse(WarResponse war, int mapPosition, List<WarAttackResponse> attacks) {}

    /**
     * A clan of a family; name, badge and member count are null while the clan has not been
     * collected yet.
     */
    record FamilyClanResponse(
            String tag,
            @Nullable String name,
            @Nullable String badgeUrl,
            @Nullable Integer memberCount) {}

    record FamilyResponse(
            @Schema(description = "Identifies the family in URLs")
            String id,

            String name,
            List<FamilyClanResponse> clans) {}

    record FamilyClanGamesResponse(
            Instant eventStart, Instant eventEnd, long totalPoints, int participants, int playersAtCap) {}

    record FamilyWarsResponse(
            @Schema(description = "Calendar month of the wars' preparation start, for example 2026-12")
            String month,

            @Schema(description = "Ended wars, regular and Clan War League")
            int wars,

            int wins,
            int losses,
            int ties) {}

    record FamilyClanMembersResponse(
            String tag,

            @Schema(description = "Null if the clan's members had not been observed yet") @Nullable
            Integer members) {}

    record FamilyMembersResponse(
            @Schema(description = "Calendar month, for example 2026-12")
            String month,

            @Schema(
                    description = "Members at the end of the month (now for the current month), summed over the clans"
                            + " whose members are known")
            int members,

            List<FamilyClanMembersResponse> clans) {}

    record FamilyHistoryResponse(
            @Schema(description = "The last 12 Clan Games events, newest first")
            List<FamilyClanGamesResponse> clanGames,

            @Schema(description = "The last 12 months, newest first")
            List<FamilyWarsResponse> wars,

            @Schema(description = "The last 12 months, newest first")
            List<FamilyMembersResponse> members) {}

    record RaidWeekendResponse(
            Instant startTime,
            Instant endTime,
            @Schema(allowableValues = {"ongoing", "ended"}) String state,
            int capitalTotalLoot,
            int raidsCompleted,
            int totalAttacks,
            int enemyDistrictsDestroyed,

            @Schema(description = "Null while the weekend is ongoing") @Nullable
            Integer offensiveReward,

            @Schema(description = "Null while the weekend is ongoing") @Nullable
            Integer defensiveReward,

            @Schema(description = "Members who attacked") int attackers,

            @Schema(
                    description =
                            "Attacks still open (ongoing) or left unused (ended), including members who did not attack")
            int unusedAttacks) {}

    record RaidMemberResponse(
            String tag,
            String name,
            int attacks,

            @Schema(description = "Attacks available, including bonus attacks")
            int attackLimit,

            int unusedAttacks,
            @Schema(description = "Capital gold looted") int capitalLoot) {}

    record RaidWeekendDetailsResponse(RaidWeekendResponse weekend, List<RaidMemberResponse> members) {}

    record LeagueSeasonResponse(
            @Schema(description = "Calendar month, for example 2026-12")
            String season,

            @Schema(allowableValues = {"preparation", "in_war", "ended"})
            String state,

            int wars,
            int wins,
            int losses,
            int ties,
            int stars,
            int attacks,

            @Schema(description = "Attacks that participants did not use in ended wars")
            int missedAttacks) {}

    record LeagueMemberResponse(
            String tag,
            String name,
            int wars,
            int attacks,

            @Schema(description = "Attacks not used in ended wars")
            int missedAttacks,

            int stars,

            @Schema(description = "Sum of the destruction of the member's attacks")
            double destruction) {}

    record LeagueSeasonDetailsResponse(
            LeagueSeasonResponse season, List<WarResponse> wars, List<LeagueMemberResponse> members) {}
}
