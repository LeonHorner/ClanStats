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

    private ResponseParsing() {}

    /** Tags of the members in a clan response. */
    static List<Tag> memberTags(JsonNode clan) {
        List<Tag> tags = new ArrayList<>();
        for (JsonNode member : clan.path("memberList")) {
            JsonValues.tag(member.path("tag")).ifPresent(tags::add);
        }
        return tags;
    }

    /** State and times of a current war response. */
    static WarStatus warStatus(JsonNode war) {
        return new WarStatus(
                WarState.parse(JsonValues.string(war.path("state")).orElse(null)),
                JsonValues.timestamp(war.path("startTime")).orElse(null),
                JsonValues.timestamp(war.path("endTime")).orElse(null));
    }
}
