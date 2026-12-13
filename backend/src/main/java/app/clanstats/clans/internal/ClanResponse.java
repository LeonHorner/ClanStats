package app.clanstats.clans.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The parts of a clan response that ClanStats stores. Members with incomplete data are skipped. */
record ClanResponse(Tag tag, String name, @Nullable String badgeUrl, List<Member> members) {

    record Member(Tag tag, String name, Role role, int townHallLevel) {}

    static Optional<ClanResponse> parse(JsonNode clan) {
        var tag = JsonValues.tag(clan.path("tag"));
        var name = JsonValues.string(clan.path("name"));
        if (tag.isEmpty() || name.isEmpty()) {
            return Optional.empty();
        }
        JsonNode badges = clan.path("badgeUrls");
        String badgeUrl = JsonValues.string(badges.path("medium"))
                .or(() -> JsonValues.string(badges.path("small")))
                .orElse(null);
        List<Member> members = new ArrayList<>();
        for (JsonNode member : clan.path("memberList")) {
            member(member).ifPresent(members::add);
        }
        return Optional.of(new ClanResponse(tag.get(), name.get(), badgeUrl, members));
    }

    private static Optional<Member> member(JsonNode member) {
        var tag = JsonValues.tag(member.path("tag"));
        var name = JsonValues.string(member.path("name"));
        var townHall = JsonValues.integer(member.path("townHallLevel"));
        if (tag.isEmpty() || name.isEmpty() || townHall.isEmpty()) {
            return Optional.empty();
        }
        Role role = JsonValues.string(member.path("role")).map(Role::parse).orElse(Role.MEMBER);
        return Optional.of(new Member(tag.get(), name.get(), role, townHall.getAsInt()));
    }
}
