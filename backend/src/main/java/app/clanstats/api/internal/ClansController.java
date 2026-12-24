package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.ClanMemberResponse;
import app.clanstats.api.internal.ApiResponses.ClanResponse;
import app.clanstats.api.internal.ApiResponses.ClanSummaryResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clans")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Clans")
class ClansController {

    private final ClanQueries clans;

    ClansController(ClanQueries clans) {
        this.clans = clans;
    }

    @GetMapping
    @Operation(summary = "Tracked clans", description = "Clans whose statistics are collected, by name.")
    List<ClanSummaryResponse> trackedClans(
            @RequestParam(defaultValue = "false")
                    @Parameter(description = "Also list clans that are no longer tracked but have statistics")
                    boolean includeFormer) {
        var views = includeFormer ? clans.trackedAndFormerClans() : clans.trackedClans();
        return views.stream()
                .map(clan -> new ClanSummaryResponse(
                        clan.tag().value(), clan.name(), clan.badgeUrl(), clan.memberCount(), clan.tracked()))
                .toList();
    }

    @GetMapping("/{tag}")
    @Operation(summary = "Clan", description = "Any clan known to ClanStats, tracked or not.")
    ClanResponse clan(@PathVariable @Parameter(description = "Clan tag, with or without #") String tag) {
        Tag clanTag = ApiParameters.tag(tag);
        var clan = clans.clan(clanTag).orElseThrow(() -> notFound(clanTag));
        return new ClanResponse(
                clan.tag().value(),
                clan.name(),
                clan.badgeUrl(),
                clan.memberCount(),
                clan.tracked(),
                clan.formerlyTracked(),
                clan.updatedAt());
    }

    @GetMapping("/{tag}/members")
    @Operation(summary = "Current members", description = "Current members by role, then name.")
    List<ClanMemberResponse> members(@PathVariable @Parameter(description = "Clan tag, with or without #") String tag) {
        Tag clanTag = ApiParameters.tag(tag);
        return clans.members(clanTag).orElseThrow(() -> notFound(clanTag)).stream()
                .map(member -> new ClanMemberResponse(
                        member.tag().value(), member.name(), member.role(), member.townHallLevel(), member.joinedAt()))
                .toList();
    }

    static NotFoundException notFound(Tag clanTag) {
        return new NotFoundException("Clan " + clanTag + " is not known");
    }
}
