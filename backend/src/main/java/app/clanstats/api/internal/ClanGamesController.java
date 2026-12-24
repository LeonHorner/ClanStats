package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.ClanGamesDayResponse;
import app.clanstats.api.internal.ApiResponses.ClanGamesDaysResponse;
import app.clanstats.api.internal.ApiResponses.ClanGamesEventResponse;
import app.clanstats.api.internal.ApiResponses.ClanGamesPlayerDaysResponse;
import app.clanstats.api.internal.ApiResponses.ClanGamesResultResponse;
import app.clanstats.api.internal.ApiResponses.ClanGamesSeasonResponse;
import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@io.swagger.v3.oas.annotations.tags.Tag(name = "Clan Games")
class ClanGamesController {

    private final ClanQueries clans;
    private final ClanGamesQueries clanGames;

    ClanGamesController(ClanQueries clans, ClanGamesQueries clanGames) {
        this.clans = clans;
        this.clanGames = clanGames;
    }

    @GetMapping("/api/v1/clan-games")
    @Operation(summary = "Clan Games events", description = "All events with their rules, newest first.")
    List<ClanGamesEventResponse> events() {
        return clanGames.events().stream().map(ApiMapping::event).toList();
    }

    @GetMapping("/api/v1/clans/{tag}/clan-games")
    @Operation(summary = "Clan Games seasons of a clan", description = "Totals per event, newest first.")
    Page<ClanGamesSeasonResponse> clanSeasons(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor) {
        Tag clanTag = knownClan(tag);
        int pageSize = Paging.limit(limit);
        return Paging.page(
                clanGames.clanSeasons(clanTag, pageSize + 1, ApiParameters.cursorInstant(cursor)),
                pageSize,
                season -> season.event().start().toString(),
                season -> new ClanGamesSeasonResponse(
                        season.event().start(),
                        season.event().end(),
                        season.event().pointsCap(),
                        season.totalPoints(),
                        season.participants(),
                        season.playersAtCap()));
    }

    @GetMapping("/api/v1/clans/{tag}/clan-games/{start}")
    @Operation(summary = "Clan Games results of a clan", description = "Points of each player in one event.")
    List<ClanGamesResultResponse> clanResults(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @PathVariable @Parameter(description = "Start of the event (ISO 8601, UTC)") String start) {
        Tag clanTag = knownClan(tag);
        Instant eventStart = ApiParameters.instant("start", start);
        return clanGames
                .clanResults(clanTag, eventStart)
                .orElseThrow(() -> new NotFoundException("No Clan Games event starts at " + eventStart))
                .stream()
                .map(result -> new ClanGamesResultResponse(
                        result.playerTag().value(),
                        result.playerName(),
                        result.points(),
                        result.reachedCap(),
                        result.pointsInAllEvents(),
                        ApiMapping.targetPoints(result.target()),
                        ApiMapping.targetStatus(result.target()),
                        ApiMapping.lateJoin(result.lateJoin())))
                .toList();
    }

    @GetMapping("/api/v1/clans/{tag}/clan-games/{start}/days")
    @Operation(
            summary = "Clan Games points per day of a clan",
            description = "Points per event day of the clan and of each player, players by points; "
                    + "both lists are empty if only the totals of the event are known.")
    ClanGamesDaysResponse clanDays(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @PathVariable @Parameter(description = "Start of the event (ISO 8601, UTC)") String start) {
        Tag clanTag = knownClan(tag);
        Instant eventStart = ApiParameters.instant("start", start);
        var days = clanGames
                .clanDays(clanTag, eventStart)
                .orElseThrow(() -> new NotFoundException("No Clan Games event starts at " + eventStart));
        return new ClanGamesDaysResponse(
                days.days().stream()
                        .map(day -> new ClanGamesDayResponse(day.day(), day.start(), day.end(), day.points()))
                        .toList(),
                days.players().stream()
                        .map(player -> new ClanGamesPlayerDaysResponse(
                                player.playerTag().value(), player.playerName(), player.pointsPerDay()))
                        .toList());
    }

    private Tag knownClan(String tag) {
        Tag clanTag = ApiParameters.tag(tag);
        if (clans.clan(clanTag).isEmpty()) {
            throw ClansController.notFound(clanTag);
        }
        return clanTag;
    }
}
