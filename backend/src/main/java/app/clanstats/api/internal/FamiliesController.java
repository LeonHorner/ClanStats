package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.FamilyClanGamesResponse;
import app.clanstats.api.internal.ApiResponses.FamilyClanMembersResponse;
import app.clanstats.api.internal.ApiResponses.FamilyClanResponse;
import app.clanstats.api.internal.ApiResponses.FamilyHistoryResponse;
import app.clanstats.api.internal.ApiResponses.FamilyMembersResponse;
import app.clanstats.api.internal.ApiResponses.FamilyResponse;
import app.clanstats.api.internal.ApiResponses.FamilyWarsResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.families.FamilyQueries;
import app.clanstats.families.FamilyQueries.FamilyView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/families")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Families")
class FamiliesController {

    private final FamilyQueries families;
    private final ClanQueries clans;

    FamiliesController(FamilyQueries families, ClanQueries clans) {
        this.families = families;
        this.clans = clans;
    }

    @GetMapping
    @Operation(summary = "Clan families", description = "The clan families of this installation with their clans.")
    List<FamilyResponse> families() {
        return families.families().stream().map(this::family).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Clan family", description = "A clan family with its clans.")
    FamilyResponse family(@PathVariable @Parameter(description = "Family id") String id) {
        return families.family(id).map(this::family).orElseThrow(() -> notFound(id));
    }

    @GetMapping("/{id}/history")
    @Operation(
            summary = "Clan family history",
            description = "Combined statistics of the family's clans over time: Clan Games points per event, ended"
                    + " wars per month and members at the end of each month.")
    FamilyHistoryResponse history(@PathVariable @Parameter(description = "Family id") String id) {
        var history = families.history(id).orElseThrow(() -> notFound(id));
        return new FamilyHistoryResponse(
                history.clanGames().stream()
                        .map(event -> new FamilyClanGamesResponse(
                                event.eventStart(),
                                event.eventEnd(),
                                event.totalPoints(),
                                event.participants(),
                                event.playersAtCap()))
                        .toList(),
                history.wars().stream()
                        .map(month -> new FamilyWarsResponse(
                                month.month().toString(), month.wars(), month.wins(), month.losses(), month.ties()))
                        .toList(),
                history.members().stream()
                        .map(month -> new FamilyMembersResponse(
                                month.month().toString(),
                                month.members(),
                                month.clans().stream()
                                        .map(clan -> new FamilyClanMembersResponse(
                                                clan.clan().value(), clan.members()))
                                        .toList()))
                        .toList());
    }

    private FamilyResponse family(FamilyView family) {
        return new FamilyResponse(
                family.id(),
                family.name(),
                family.clans().stream()
                        .map(tag -> clans.clan(tag)
                                .map(clan -> new FamilyClanResponse(
                                        tag.value(), clan.name(), clan.badgeUrl(), clan.memberCount()))
                                .orElseGet(() -> new FamilyClanResponse(tag.value(), null, null, null)))
                        .toList());
    }

    private static NotFoundException notFound(String id) {
        return new NotFoundException("No clan family '" + id + "'");
    }
}
