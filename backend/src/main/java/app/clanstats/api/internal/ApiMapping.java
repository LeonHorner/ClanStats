package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.WarAttackResponse;
import app.clanstats.api.internal.ApiResponses.WarLeagueRoundResponse;
import app.clanstats.api.internal.ApiResponses.WarResponse;
import app.clanstats.api.internal.ApiResponses.WarTeamResponse;
import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clangames.ClanGamesQueries.EventView;
import app.clanstats.clangames.ClanGamesQueries.TargetView;
import app.clanstats.wars.WarQueries.AttackView;
import app.clanstats.wars.WarQueries.TeamView;
import app.clanstats.wars.WarQueries.WarView;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Maps module read models to API responses. */
final class ApiMapping {

    private ApiMapping() {}

    static @Nullable Integer targetPoints(@Nullable TargetView target) {
        return target == null ? null : target.points();
    }

    static @Nullable String targetStatus(@Nullable TargetView target) {
        return target == null ? null : target.status().name().toLowerCase(Locale.ROOT);
    }

    static ApiResponses.@Nullable ClanGamesLateJoinResponse lateJoin(ClanGamesQueries.@Nullable LateJoinView lateJoin) {
        return lateJoin == null
                ? null
                : new ApiResponses.ClanGamesLateJoinResponse(
                        lateJoin.joinedAt(),
                        lateJoin.day(),
                        lateJoin.remaining().toSeconds());
    }

    static ApiResponses.ClanGamesEventResponse event(EventView event) {
        return new ApiResponses.ClanGamesEventResponse(event.start(), event.end(), event.pointsCap());
    }

    static WarResponse war(WarView war) {
        return new WarResponse(
                war.preparationStartTime(),
                war.startTime(),
                war.endTime(),
                war.state(),
                war.result(),
                war.teamSize(),
                war.attacksPerMember(),
                team(war.clan()),
                team(war.opponent()),
                war.league() == null
                        ? null
                        : new WarLeagueRoundResponse(
                                war.league().season().toString(), war.league().round()));
    }

    static List<WarAttackResponse> attacks(List<AttackView> attacks) {
        return attacks.stream()
                .map(attack -> new WarAttackResponse(
                        attack.order(),
                        attack.defenderTag().value(),
                        attack.stars(),
                        attack.destruction().doubleValue(),
                        attack.durationSeconds()))
                .toList();
    }

    private static WarTeamResponse team(TeamView team) {
        return new WarTeamResponse(
                team.tag().value(),
                team.name(),
                team.badgeUrl(),
                team.stars(),
                team.destruction().doubleValue());
    }
}
