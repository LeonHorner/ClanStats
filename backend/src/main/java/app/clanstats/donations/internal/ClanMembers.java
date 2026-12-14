package app.clanstats.donations.internal;

import app.clanstats.coc.JsonValues;
import app.clanstats.coc.Tag;
import app.clanstats.donations.internal.DonationRules.Counters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The parts of a clan response that donation processing needs. Members without tag or name are skipped. */
record ClanMembers(Tag tag, String name, @Nullable String badgeUrl, List<Member> members) {

    /** @param counters the member's counters, or null if the response did not contain valid ones */
    record Member(
            Tag tag,
            String name,
            int townHallLevel,
            @Nullable Counters counters) {}

    static Optional<ClanMembers> parse(JsonNode clan) {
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
        return Optional.of(new ClanMembers(tag.get(), name.get(), badgeUrl, List.copyOf(members)));
    }

    private static Optional<Member> member(JsonNode member) {
        var tag = JsonValues.tag(member.path("tag"));
        var name = JsonValues.string(member.path("name"));
        var townHall = JsonValues.integer(member.path("townHallLevel"));
        if (tag.isEmpty() || name.isEmpty() || townHall.isEmpty()) {
            return Optional.empty();
        }
        var donated = JsonValues.integer(member.path("donations"));
        var received = JsonValues.integer(member.path("donationsReceived"));
        Counters counters =
                donated.isPresent() && received.isPresent() && donated.getAsInt() >= 0 && received.getAsInt() >= 0
                        ? new Counters(donated.getAsInt(), received.getAsInt())
                        : null;
        return Optional.of(new Member(tag.get(), name.get(), townHall.getAsInt(), counters));
    }
}
