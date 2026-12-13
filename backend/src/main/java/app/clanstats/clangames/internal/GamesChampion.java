package app.clanstats.clangames.internal;

import app.clanstats.coc.JsonValues;
import java.util.OptionalLong;
import tools.jackson.databind.JsonNode;

/**
 * The lifetime Clan Games point counter of a player: the {@code Games Champion} achievement.
 * Achievement names are matched as plain strings; other shapes count as missing data.
 */
final class GamesChampion {

    static final String ACHIEVEMENT = "Games Champion";

    private GamesChampion() {}

    /** The counter value, or empty if it is missing or malformed. */
    static OptionalLong value(JsonNode player) {
        JsonNode achievements = player.path("achievements");
        if (!achievements.isArray()) {
            return OptionalLong.empty();
        }
        for (JsonNode achievement : achievements) {
            if (JsonValues.string(achievement.path("name"))
                    .filter(ACHIEVEMENT::equals)
                    .isPresent()) {
                JsonNode value = achievement.path("value");
                return value.isIntegralNumber() && value.canConvertToLong() && value.asLong() >= 0
                        ? OptionalLong.of(value.asLong())
                        : OptionalLong.empty();
            }
        }
        return OptionalLong.empty();
    }
}
