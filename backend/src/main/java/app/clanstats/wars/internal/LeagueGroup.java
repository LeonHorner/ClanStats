package app.clanstats.wars.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * A Clan War League group response from the perspective of a tracked clan: the league season, the
 * group's state and the war tags of each round.
 */
record LeagueGroup(YearMonth season, WarState state, Team clan, List<Round> rounds) {

    /** The war tag of a round that has not been set up yet. */
    private static final Tag NO_WAR = new Tag("#0");

    record Team(Tag tag, String name, @Nullable String badgeUrl) {}

    /** A round (numbered from 1) with the tags of all its wars, without placeholders. */
    record Round(int number, List<Tag> warTags) {}

    /**
     * Reads the group of {@code clanTag}; empty if the season, a known state or the clan itself is
     * missing.
     */
    static Optional<LeagueGroup> parse(JsonNode group, Tag clanTag) {
        Optional<YearMonth> season = JsonValues.string(group.path("season")).flatMap(LeagueGroup::season);
        WarState state = WarState.parse(JsonValues.string(group.path("state")).orElse(null));
        Optional<Team> clan = team(group, clanTag);
        if (season.isEmpty() || state == WarState.UNKNOWN || state == WarState.NOT_IN_WAR || clan.isEmpty()) {
            return Optional.empty();
        }
        List<Round> rounds = new ArrayList<>();
        for (JsonNode round : group.path("rounds")) {
            List<Tag> tags = new ArrayList<>();
            for (JsonNode warTag : round.path("warTags")) {
                JsonValues.tag(warTag).filter(tag -> !tag.equals(NO_WAR)).ifPresent(tags::add);
            }
            rounds.add(new Round(rounds.size() + 1, tags));
        }
        return Optional.of(new LeagueGroup(season.get(), state, clan.get(), rounds));
    }

    private static Optional<YearMonth> season(String value) {
        try {
            return Optional.of(YearMonth.parse(value));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private static Optional<Team> team(JsonNode group, Tag clanTag) {
        for (JsonNode clan : group.path("clans")) {
            if (JsonValues.tag(clan.path("tag")).filter(clanTag::equals).isPresent()) {
                var name = JsonValues.string(clan.path("name"));
                String badge = JsonValues.string(clan.path("badgeUrls").path("medium"))
                        .or(() -> JsonValues.string(clan.path("badgeUrls").path("small")))
                        .orElse(null);
                return name.map(n -> new Team(clanTag, n, badge));
            }
        }
        return Optional.empty();
    }
}
