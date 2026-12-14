package app.clanstats.raids.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * A Raid Weekend from a clan's Raid Weekends response. Weekends without the required data are
 * skipped; so are members with incomplete data.
 */
record RaidWeekend(
        Instant startTime,
        Instant endTime,
        boolean ongoing,
        int capitalTotalLoot,
        int raidsCompleted,
        int totalAttacks,
        int enemyDistrictsDestroyed,
        @Nullable Integer offensiveReward,
        @Nullable Integer defensiveReward,
        List<Member> members) {

    record Member(Tag tag, String name, int attacks, int attackLimit, int bonusAttackLimit, int capitalLoot) {}

    /**
     * Reads all weekends of a response, which lists them in {@code items} (observed) or as a plain
     * array (official schema). Rewards are only read once a weekend has ended.
     */
    static List<RaidWeekend> parseAll(JsonNode response) {
        JsonNode items = response.isArray() ? response : response.path("items");
        List<RaidWeekend> weekends = new ArrayList<>();
        for (JsonNode weekend : items) {
            parse(weekend).ifPresent(weekends::add);
        }
        return weekends;
    }

    private static Optional<RaidWeekend> parse(JsonNode weekend) {
        var state = JsonValues.string(weekend.path("state"));
        var start = JsonValues.timestamp(weekend.path("startTime"));
        var end = JsonValues.timestamp(weekend.path("endTime"));
        var loot = JsonValues.integer(weekend.path("capitalTotalLoot"));
        var raids = JsonValues.integer(weekend.path("raidsCompleted"));
        var attacks = JsonValues.integer(weekend.path("totalAttacks"));
        var districts = JsonValues.integer(weekend.path("enemyDistrictsDestroyed"));
        boolean ongoing = state.filter("ongoing"::equalsIgnoreCase).isPresent();
        boolean ended = state.filter("ended"::equalsIgnoreCase).isPresent();
        if ((!ongoing && !ended)
                || start.isEmpty()
                || end.isEmpty()
                || !start.get().isBefore(end.get())
                || loot.isEmpty()
                || raids.isEmpty()
                || attacks.isEmpty()
                || districts.isEmpty()) {
            return Optional.empty();
        }
        List<Member> members = new ArrayList<>();
        for (JsonNode member : weekend.path("members")) {
            member(member).ifPresent(members::add);
        }
        return Optional.of(new RaidWeekend(
                start.get(),
                end.get(),
                ongoing,
                loot.getAsInt(),
                raids.getAsInt(),
                attacks.getAsInt(),
                districts.getAsInt(),
                ended ? reward(weekend.path("offensiveReward")) : null,
                ended ? reward(weekend.path("defensiveReward")) : null,
                members));
    }

    private static @Nullable Integer reward(JsonNode value) {
        var reward = JsonValues.integer(value);
        return reward.isPresent() ? reward.getAsInt() : null;
    }

    private static Optional<Member> member(JsonNode member) {
        var tag = JsonValues.tag(member.path("tag"));
        var name = JsonValues.string(member.path("name"));
        var attacks = JsonValues.integer(member.path("attacks"));
        var limit = JsonValues.integer(member.path("attackLimit"));
        var bonus = JsonValues.integer(member.path("bonusAttackLimit"));
        var loot = JsonValues.integer(member.path("capitalResourcesLooted"));
        if (tag.isEmpty() || name.isEmpty() || attacks.isEmpty() || limit.isEmpty() || loot.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Member(
                tag.get(),
                name.get(),
                attacks.getAsInt(),
                limit.getAsInt(),
                bonus.isPresent() ? bonus.getAsInt() : 0,
                loot.getAsInt()));
    }
}
