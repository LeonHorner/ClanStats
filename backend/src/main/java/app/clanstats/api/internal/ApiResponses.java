package app.clanstats.api.internal;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Response types of {@code /api/v1}. Tags are normalized ({@code #2PQ0LY}), times are UTC. */
final class ApiResponses {

    private ApiResponses() {}

    record ClanSummaryResponse(
            String tag, String name, @Nullable String badgeUrl, int memberCount) {}

    record ClanResponse(
            String tag, String name, @Nullable String badgeUrl, int memberCount, boolean tracked, Instant updatedAt) {}

    record ClanMemberResponse(String tag, String name, String role, int townHallLevel, Instant joinedAt) {}

    record PlayerClanResponse(String tag, String name, String role, Instant joinedAt) {}

    record PlayerResponse(
            String tag,
            String name,
            int townHallLevel,
            @Nullable PlayerClanResponse clan,
            Instant updatedAt) {}

    record ClanGamesEventResponse(Instant start, Instant end, int pointsCap) {}

    record ClanGamesSeasonResponse(
            Instant start, Instant end, int pointsCap, long totalPoints, int participants, int playersAtCap) {}

    record ClanGamesResultResponse(String tag, String name, int points, boolean reachedCap) {}

    record PlayerClanGamesSeasonResponse(
            Instant start,
            Instant end,
            int pointsCap,
            String clanTag,
            String clanName,
            int points,
            boolean reachedCap) {}

    record WarTeamResponse(
            String tag, String name, @Nullable String badgeUrl, int stars, double destruction) {}

    record WarResponse(
            Instant preparationStartTime,
            Instant startTime,
            Instant endTime,
            String state,
            @Nullable String result,
            int teamSize,
            int attacksPerMember,
            WarTeamResponse clan,
            WarTeamResponse opponent) {}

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
}
