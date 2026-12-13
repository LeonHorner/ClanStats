package app.clanstats.clans.internal;

import app.clanstats.coc.Tag;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Differences between the stored open memberships of a clan and its current member list. */
record MembershipChanges(List<ClanResponse.Member> joined, List<Tag> left, List<ClanResponse.Member> roleChanged) {

    static MembershipChanges between(Map<Tag, Role> open, List<ClanResponse.Member> current) {
        Set<Tag> currentTags = current.stream().map(ClanResponse.Member::tag).collect(Collectors.toSet());
        List<ClanResponse.Member> joined = current.stream()
                .filter(member -> !open.containsKey(member.tag()))
                .toList();
        List<Tag> left =
                open.keySet().stream().filter(tag -> !currentTags.contains(tag)).toList();
        List<ClanResponse.Member> roleChanged = current.stream()
                .filter(member -> open.containsKey(member.tag()) && open.get(member.tag()) != member.role())
                .toList();
        return new MembershipChanges(joined, left, roleChanged);
    }

    boolean isEmpty() {
        return joined.isEmpty() && left.isEmpty() && roleChanged.isEmpty();
    }
}
