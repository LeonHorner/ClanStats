package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.PlayerClanGamesSeasonResponse;
import app.clanstats.api.internal.ApiResponses.PlayerClanResponse;
import app.clanstats.api.internal.ApiResponses.PlayerResponse;
import app.clanstats.api.internal.ApiResponses.PlayerSummaryClanResponse;
import app.clanstats.api.internal.ApiResponses.PlayerSummaryResponse;
import app.clanstats.api.internal.ApiResponses.PlayerWarResponse;
import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.wars.WarQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/players")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Players")
class PlayersController {

    private final ClanQueries clans;
    private final ClanGamesQueries clanGames;
    private final WarQueries wars;

    PlayersController(ClanQueries clans, ClanGamesQueries clanGames, WarQueries wars) {
        this.clans = clans;
        this.clanGames = clanGames;
        this.wars = wars;
    }

    @GetMapping
    @Operation(
            summary = "Search players",
            description = "Current and former members of the clans ClanStats follows or followed, by name; "
                    + "paged by limit and cursor.")
    Page<PlayerSummaryResponse> search(
            @RequestParam
                    @Parameter(
                            description =
                                    "Part of the name or tag, 2 to 50 characters; upper and lower case are the same")
                    String query,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor) {
        int pageSize = Paging.limit(limit);
        return Paging.page(
                clans.searchPlayers(ApiParameters.searchText(query), pageSize + 1, ApiParameters.cursorPlayer(cursor)),
                pageSize,
                player -> ApiParameters.playerKey(player.name(), player.tag()),
                player -> new PlayerSummaryResponse(
                        player.tag().value(),
                        player.name(),
                        player.clan() == null
                                ? null
                                : new PlayerSummaryClanResponse(
                                        player.clan().tag().value(),
                                        player.clan().name())));
    }

    @GetMapping("/{tag}")
    @Operation(summary = "Player", description = "A player seen in a tracked clan, with their current clan.")
    PlayerResponse player(@PathVariable @Parameter(description = "Player tag, with or without #") String tag) {
        Tag playerTag = ApiParameters.tag(tag);
        var player = clans.player(playerTag)
                .orElseThrow(() -> new NotFoundException("Player " + playerTag + " is not known"));
        var clan = player.clan();
        return new PlayerResponse(
                player.tag().value(),
                player.name(),
                player.townHallLevel(),
                clan == null
                        ? null
                        : new PlayerClanResponse(clan.tag().value(), clan.name(), clan.role(), clan.joinedAt()),
                player.updatedAt());
    }

    @GetMapping("/{tag}/clan-games")
    @Operation(summary = "Clan Games results of a player", description = "Newest first; paged by limit and cursor.")
    Page<PlayerClanGamesSeasonResponse> clanGames(
            @PathVariable @Parameter(description = "Player tag, with or without #") String tag,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor) {
        Tag playerTag = ApiParameters.tag(tag);
        int pageSize = Paging.limit(limit);
        return Paging.page(
                clanGames.playerSeasons(playerTag, pageSize + 1, ApiParameters.cursorInstant(cursor)),
                pageSize,
                season -> season.event().start().toString(),
                season -> new PlayerClanGamesSeasonResponse(
                        season.event().start(),
                        season.event().end(),
                        season.event().pointsCap(),
                        season.clanTag().value(),
                        season.clanName(),
                        season.points(),
                        season.reachedCap(),
                        ApiMapping.targetPoints(season.target()),
                        ApiMapping.targetStatus(season.target()),
                        ApiMapping.lateJoin(season.lateJoin()),
                        season.pointsPerDay()));
    }

    @GetMapping("/{tag}/wars")
    @Operation(summary = "Wars of a player", description = "Wars the player fought for a tracked clan, newest first.")
    Page<PlayerWarResponse> wars(
            @PathVariable @Parameter(description = "Player tag, with or without #") String tag,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor) {
        Tag playerTag = ApiParameters.tag(tag);
        int pageSize = Paging.limit(limit);
        return Paging.page(
                wars.playerWars(playerTag, pageSize + 1, ApiParameters.cursorInstant(cursor)),
                pageSize,
                war -> war.war().preparationStartTime().toString(),
                war -> new PlayerWarResponse(
                        ApiMapping.war(war.war()), war.mapPosition(), ApiMapping.attacks(war.attacks())));
    }
}
