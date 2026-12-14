package app.clanstats.api.internal;

import app.clanstats.api.internal.ApiResponses.WarDetailsResponse;
import app.clanstats.api.internal.ApiResponses.WarParticipantResponse;
import app.clanstats.api.internal.ApiResponses.WarResponse;
import app.clanstats.clans.ClanQueries;
import app.clanstats.coc.Tag;
import app.clanstats.wars.WarQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clans/{tag}/wars")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Wars")
class WarsController {

    private final ClanQueries clans;
    private final WarQueries wars;

    WarsController(ClanQueries clans, WarQueries wars) {
        this.clans = clans;
        this.wars = wars;
    }

    @GetMapping
    @Operation(
            summary = "Wars of a clan",
            description = "Regular and Clan War League wars, newest first; paged by limit and cursor.")
    Page<WarResponse> wars(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @RequestParam(required = false) @Nullable Integer limit,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(required = false)
                    @Parameter(
                            description = "Only regular or only Clan War League wars; all if omitted",
                            schema = @Schema(allowableValues = {"regular", "league"}))
                    @Nullable
                    String type) {
        Tag clanTag = ApiParameters.tag(tag);
        WarQueries.WarType warType = type == null ? null : warType(type);
        if (clans.clan(clanTag).isEmpty()) {
            throw ClansController.notFound(clanTag);
        }
        int pageSize = Paging.limit(limit);
        return Paging.page(
                wars.clanWars(clanTag, pageSize + 1, ApiParameters.cursorInstant(cursor), warType),
                pageSize,
                war -> war.preparationStartTime().toString(),
                ApiMapping::war);
    }

    private static WarQueries.WarType warType(String type) {
        return switch (type) {
            case "regular" -> WarQueries.WarType.REGULAR;
            case "league" -> WarQueries.WarType.LEAGUE;
            default -> throw new BadRequestException("type must be regular or league");
        };
    }

    @GetMapping("/{preparationStartTime}")
    @Operation(summary = "War details", description = "A war with all participants and their attacks.")
    WarDetailsResponse war(
            @PathVariable @Parameter(description = "Clan tag, with or without #") String tag,
            @PathVariable @Parameter(description = "Start of the preparation day (ISO 8601, UTC)")
                    String preparationStartTime) {
        Tag clanTag = ApiParameters.tag(tag);
        Instant preparation = ApiParameters.instant("preparationStartTime", preparationStartTime);
        var details = wars.war(clanTag, preparation)
                .orElseThrow(() -> new NotFoundException("Clan " + clanTag + " has no war prepared at " + preparation));
        return new WarDetailsResponse(
                ApiMapping.war(details.war()),
                details.participants().stream()
                        .map(p -> new WarParticipantResponse(
                                p.side(),
                                p.tag().value(),
                                p.name(),
                                p.townHallLevel(),
                                p.mapPosition(),
                                ApiMapping.attacks(p.attacks())))
                        .toList());
    }
}
