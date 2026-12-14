package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.RaidMemberResponse;
import app.clanstats.api.internal.ApiResponses.RaidWeekendDetailsResponse;
import app.clanstats.api.internal.ApiResponses.RaidWeekendResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.raids.RaidQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clans/{tag}/raid-weekends")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Raid Weekends")
class RaidWeekendsController {

    private final ClanQueries clans;
    private final RaidQueries raids;

    RaidWeekendsController(ClanQueries clans, RaidQueries raids) {
        this.clans = clans;
        this.raids = raids;
    }

    @GetMapping
    @Operation(
            summary = "Raid Weekends of a clan",
            description = "Clan Capital Raid Weekends with totals and unused attacks, newest first; paged by limit"
                    + " and cursor.")
    Page<RaidWeekendResponse> raidWeekends(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor) {
        Tag clanTag = ApiParameters.tag(tag);
        if (clans.clan(clanTag).isEmpty()) {
            throw ClansController.notFound(clanTag);
        }
        int pageSize = Paging.limit(limit);
        return Paging.page(
                raids.clanWeekends(clanTag, pageSize + 1, ApiParameters.cursorInstant(cursor)),
                pageSize,
                weekend -> weekend.startTime().toString(),
                RaidWeekendsController::weekend);
    }

    @GetMapping("/{startTime}")
    @Operation(
            summary = "Raid Weekend details",
            description = "A Raid Weekend with every member: attacks, unused attacks and capital gold looted."
                    + " Members who did not attack are included with all attacks unused.")
    RaidWeekendDetailsResponse raidWeekend(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @PathVariable @Parameter(description = "Start of the weekend (ISO 8601, UTC)") String startTime) {
        Tag clanTag = ApiParameters.tag(tag);
        Instant start = ApiParameters.instant("startTime", startTime);
        var details = raids.weekend(clanTag, start)
                .orElseThrow(
                        () -> new NotFoundException("Clan " + clanTag + " has no Raid Weekend starting at " + start));
        return new RaidWeekendDetailsResponse(
                weekend(details.weekend()),
                details.members().stream()
                        .map(member -> new RaidMemberResponse(
                                member.tag().value(),
                                member.name(),
                                member.attacks(),
                                member.attackLimit(),
                                member.unusedAttacks(),
                                member.capitalLoot()))
                        .toList());
    }

    private static RaidWeekendResponse weekend(RaidQueries.WeekendView weekend) {
        return new RaidWeekendResponse(
                weekend.startTime(),
                weekend.endTime(),
                weekend.state(),
                weekend.capitalTotalLoot(),
                weekend.raidsCompleted(),
                weekend.totalAttacks(),
                weekend.enemyDistrictsDestroyed(),
                weekend.offensiveReward(),
                weekend.defensiveReward(),
                weekend.attackers(),
                weekend.unusedAttacks());
    }
}
