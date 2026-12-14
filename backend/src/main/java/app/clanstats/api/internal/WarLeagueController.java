package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.LeagueMemberResponse;
import app.clanstats.api.internal.ApiResponses.LeagueSeasonDetailsResponse;
import app.clanstats.api.internal.ApiResponses.LeagueSeasonResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.wars.WarQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clans/{tag}/war-league")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Wars")
class WarLeagueController {

    private final ClanQueries clans;
    private final WarQueries wars;

    WarLeagueController(ClanQueries clans, WarQueries wars) {
        this.clans = clans;
        this.wars = wars;
    }

    @GetMapping
    @Operation(
            summary = "Clan War League seasons of a clan",
            description = "Results, stars and used and missed attacks per league season, newest first.")
    List<LeagueSeasonResponse> leagueSeasons(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag) {
        Tag clanTag = ApiParameters.tag(tag);
        if (clans.clan(clanTag).isEmpty()) {
            throw ClansController.notFound(clanTag);
        }
        return wars.leagueSeasons(clanTag).stream()
                .map(WarLeagueController::season)
                .toList();
    }

    @GetMapping("/{season}")
    @Operation(
            summary = "Clan War League season of a clan",
            description = "The season's wars in round order and each member's attacks, stars and missed attacks.")
    LeagueSeasonDetailsResponse leagueSeason(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @PathVariable @Parameter(description = "League season as a calendar month, for example 2026-12")
                    String season) {
        Tag clanTag = ApiParameters.tag(tag);
        YearMonth month = month(season);
        var details = wars.leagueSeason(clanTag, month)
                .orElseThrow(
                        () -> new NotFoundException("Clan " + clanTag + " has no Clan War League season " + month));
        return new LeagueSeasonDetailsResponse(
                season(details.season()),
                details.wars().stream().map(ApiMapping::war).toList(),
                details.members().stream()
                        .map(member -> new LeagueMemberResponse(
                                member.tag().value(),
                                member.name(),
                                member.wars(),
                                member.attacks(),
                                member.missedAttacks(),
                                member.stars(),
                                member.destruction().doubleValue()))
                        .toList());
    }

    private static YearMonth month(String season) {
        try {
            return YearMonth.parse(season);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("season must be a calendar month, for example 2026-12");
        }
    }

    private static LeagueSeasonResponse season(WarQueries.LeagueSeasonView season) {
        return new LeagueSeasonResponse(
                season.season().toString(),
                season.state(),
                season.wars(),
                season.wins(),
                season.losses(),
                season.ties(),
                season.stars(),
                season.attacks(),
                season.missedAttacks());
    }
}
