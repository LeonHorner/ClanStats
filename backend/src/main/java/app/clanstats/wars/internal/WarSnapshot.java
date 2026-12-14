package app.clanstats.wars.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import app.clanstats.coc.WarState;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * A current war response from the perspective of a tracked clan. Wars without the required data
 * are not read at all; members and attacks with incomplete data are skipped.
 */
record WarSnapshot(
        WarState state,
        int teamSize,
        int attacksPerMember,
        Instant preparationStartTime,
        Instant startTime,
        Instant endTime,
        Team clan,
        Team opponent,
        List<Attack> attacks) {

    private static final Set<WarState> STORED = Set.of(WarState.PREPARATION, WarState.IN_WAR, WarState.ENDED);

    record Team(
            Tag tag, String name, @Nullable String badgeUrl, int stars, BigDecimal destruction, List<Member> members) {}

    record Member(Tag tag, String name, int townHallLevel, int mapPosition) {}

    record Attack(
            Side side,
            int order,
            Tag attacker,
            Tag defender,
            int stars,
            BigDecimal destruction,
            @Nullable Integer durationSeconds) {}

    /** Reads the war of {@code clanTag}; empty if there is no war in progress or data is missing. */
    static Optional<WarSnapshot> parse(JsonNode war, Tag clanTag) {
        return parse(war, clanTag, JsonValues.integer(war.path("attacksPerMember")));
    }

    /**
     * Reads a Clan War League war of {@code clanTag}. League wars allow one attack per member; their
     * responses may lack {@code attacksPerMember} (verify).
     */
    static Optional<WarSnapshot> parseLeague(JsonNode war, Tag clanTag) {
        var attacksPerMember = JsonValues.integer(war.path("attacksPerMember"));
        return parse(war, clanTag, attacksPerMember.isPresent() ? attacksPerMember : OptionalInt.of(1));
    }

    private static Optional<WarSnapshot> parse(JsonNode war, Tag clanTag, OptionalInt attacksPerMember) {
        WarState state = WarState.parse(JsonValues.string(war.path("state")).orElse(null));
        var teamSize = JsonValues.integer(war.path("teamSize"));
        var preparation = JsonValues.timestamp(war.path("preparationStartTime"));
        var start = JsonValues.timestamp(war.path("startTime"));
        var end = JsonValues.timestamp(war.path("endTime"));
        if (!STORED.contains(state)
                || teamSize.isEmpty()
                || attacksPerMember.isEmpty()
                || preparation.isEmpty()
                || start.isEmpty()
                || end.isEmpty()) {
            return Optional.empty();
        }
        JsonNode first = war.path("clan");
        JsonNode second = war.path("opponent");
        boolean swapped =
                JsonValues.tag(second.path("tag")).filter(clanTag::equals).isPresent();
        JsonNode own = swapped ? second : first;
        JsonNode other = swapped ? first : second;
        var clan = team(own).filter(team -> team.tag().equals(clanTag));
        var opponent = team(other);
        if (clan.isEmpty() || opponent.isEmpty()) {
            return Optional.empty();
        }
        List<Attack> attacks = new ArrayList<>(attacks(own, Side.CLAN));
        attacks.addAll(attacks(other, Side.OPPONENT));
        attacks.sort(Comparator.comparingInt(Attack::order));
        return Optional.of(new WarSnapshot(
                state,
                teamSize.getAsInt(),
                attacksPerMember.getAsInt(),
                preparation.get(),
                start.get(),
                end.get(),
                clan.get(),
                opponent.get(),
                attacks));
    }

    private static Optional<Team> team(JsonNode team) {
        var tag = JsonValues.tag(team.path("tag"));
        var name = JsonValues.string(team.path("name"));
        var stars = JsonValues.integer(team.path("stars"));
        var destruction = JsonValues.decimal(team.path("destructionPercentage"));
        if (tag.isEmpty() || name.isEmpty() || stars.isEmpty() || destruction.isEmpty()) {
            return Optional.empty();
        }
        String badge = JsonValues.string(team.path("badgeUrls").path("medium"))
                .or(() -> JsonValues.string(team.path("badgeUrls").path("small")))
                .orElse(null);
        List<Member> members = new ArrayList<>();
        for (JsonNode member : team.path("members")) {
            member(member).ifPresent(members::add);
        }
        return Optional.of(new Team(tag.get(), name.get(), badge, stars.getAsInt(), destruction.get(), members));
    }

    private static Optional<Member> member(JsonNode member) {
        var tag = JsonValues.tag(member.path("tag"));
        var name = JsonValues.string(member.path("name"));
        var townHall = JsonValues.integer(member.path("townhallLevel"));
        var position = JsonValues.integer(member.path("mapPosition"));
        if (tag.isEmpty() || name.isEmpty() || townHall.isEmpty() || position.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Member(tag.get(), name.get(), townHall.getAsInt(), position.getAsInt()));
    }

    private static List<Attack> attacks(JsonNode team, Side side) {
        List<Attack> attacks = new ArrayList<>();
        for (JsonNode member : team.path("members")) {
            for (JsonNode attack : member.path("attacks")) {
                attack(attack, side).ifPresent(attacks::add);
            }
        }
        return attacks;
    }

    private static Optional<Attack> attack(JsonNode attack, Side side) {
        var order = JsonValues.integer(attack.path("order"));
        var attacker = JsonValues.tag(attack.path("attackerTag"));
        var defender = JsonValues.tag(attack.path("defenderTag"));
        var stars = JsonValues.integer(attack.path("stars"));
        var destruction = JsonValues.decimal(attack.path("destructionPercentage"));
        if (order.isEmpty() || attacker.isEmpty() || defender.isEmpty() || stars.isEmpty() || destruction.isEmpty()) {
            return Optional.empty();
        }
        var duration = JsonValues.integer(attack.path("duration"));
        return Optional.of(new Attack(
                side,
                order.getAsInt(),
                attacker.get(),
                defender.get(),
                stars.getAsInt(),
                destruction.get(),
                duration.isPresent() ? duration.getAsInt() : null));
    }
}
