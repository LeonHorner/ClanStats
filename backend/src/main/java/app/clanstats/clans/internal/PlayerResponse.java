package app.clanstats.clans.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/** The parts of a player response that the clans module stores. */
record PlayerResponse(Tag tag, String name, int townHallLevel) {

    static Optional<PlayerResponse> parse(JsonNode player) {
        var tag = JsonValues.tag(player.path("tag"));
        var name = JsonValues.string(player.path("name"));
        var townHall = JsonValues.integer(player.path("townHallLevel"));
        if (tag.isEmpty() || name.isEmpty() || townHall.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PlayerResponse(tag.get(), name.get(), townHall.getAsInt()));
    }
}
