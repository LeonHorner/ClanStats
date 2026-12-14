package app.clanstats.collector.jobs;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Reads the parts of API responses that the collector needs for scheduling. Missing or malformed
 * values are skipped instead of failing the job.
 */
final class ResponseParsing {

    /** The war tag of a league round that has not been set up yet. */
    private static final Tag NO_WAR = new Tag("#0");

    private ResponseParsing() {}

    /** Tags of the members in a clan response. */
    static List<Tag> memberTags(JsonNode clan) {
        List<Tag> tags = new ArrayList<>();
        for (JsonNode member : clan.path("memberList")) {
            JsonValues.tag(member.path("tag")).ifPresent(tags::add);
        }
        return tags;
    }

    /**
     * War tags of all rounds in a Clan War League group response. Rounds whose wars are not set up
     * yet list the placeholder tag {@code #0}, which is skipped.
     */
    static List<Tag> leagueWarTags(JsonNode group) {
        List<Tag> tags = new ArrayList<>();
        for (JsonNode round : group.path("rounds")) {
            for (JsonNode warTag : round.path("warTags")) {
                JsonValues.tag(warTag).filter(tag -> !tag.equals(NO_WAR)).ifPresent(tags::add);
            }
        }
        return tags;
    }

    /** State of a Clan War League group response: preparation, in war or ended. */
    static WarState leagueGroupState(JsonNode group) {
        return WarState.parse(JsonValues.string(group.path("state")).orElse(null));
    }

    /** Tags of both clans of a war response. */
    static List<Tag> warClanTags(JsonNode war) {
        List<Tag> tags = new ArrayList<>();
        JsonValues.tag(war.path("clan").path("tag")).ifPresent(tags::add);
        JsonValues.tag(war.path("opponent").path("tag")).ifPresent(tags::add);
        return tags;
    }

    /**
     * Whether the newest Raid Weekend in a response is ongoing, and when it ends. The response lists
     * weekends newest first in {@code items} (observed) or as a plain array (official schema).
     */
    static RaidStatus raidStatus(JsonNode raids) {
        JsonNode latest = raids.isArray() ? raids.path(0) : raids.path("items").path(0);
        boolean ongoing = JsonValues.string(latest.path("state"))
                .filter("ongoing"::equalsIgnoreCase)
                .isPresent();
        return new RaidStatus(
                ongoing, JsonValues.timestamp(latest.path("endTime")).orElse(null));
    }

    /** State and times of a current war response. */
    static WarStatus warStatus(JsonNode war) {
        return new WarStatus(
                WarState.parse(JsonValues.string(war.path("state")).orElse(null)),
                JsonValues.timestamp(war.path("startTime")).orElse(null),
                JsonValues.timestamp(war.path("endTime")).orElse(null));
    }
}
