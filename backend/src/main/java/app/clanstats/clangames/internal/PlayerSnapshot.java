package app.clanstats.clangames.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import java.util.Optional;
import java.util.OptionalLong;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The parts of a player response that Clan Games processing needs. */
record PlayerSnapshot(
        Tag tag, String name, int townHallLevel, @Nullable ClanRef clan, OptionalLong gamesChampion) {

    /** The clan the player belongs to. */
    record ClanRef(Tag tag, String name, @Nullable String badgeUrl) {}

    static Optional<PlayerSnapshot> parse(JsonNode player) {
        var tag = JsonValues.tag(player.path("tag"));
        var name = JsonValues.string(player.path("name"));
        var townHall = JsonValues.integer(player.path("townHallLevel"));
        if (tag.isEmpty() || name.isEmpty() || townHall.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new PlayerSnapshot(
                tag.get(), name.get(), townHall.getAsInt(), clan(player.path("clan")), GamesChampion.value(player)));
    }

    private static @Nullable ClanRef clan(JsonNode clan) {
        var tag = JsonValues.tag(clan.path("tag"));
        var name = JsonValues.string(clan.path("name"));
        if (tag.isEmpty() || name.isEmpty()) {
            return null;
        }
        JsonNode badges = clan.path("badgeUrls");
        String badge = JsonValues.string(badges.path("medium"))
                .or(() -> JsonValues.string(badges.path("small")))
                .orElse(null);
        return new ClanRef(tag.get(), name.get(), badge);
    }
}
