package app.clanstats.raids.internal;

import app.clanstats.coc.Tag;
import app.clanstats.raids.RaidQueries.MemberView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The members of a Raid Weekend with their unused attacks. Members who attacked have their own limit
 * including bonus attacks; members of the clan who did not attack get the base limit of the weekend's
 * attackers, or {@link #DEFAULT_ATTACK_LIMIT} if nobody attacked.
 */
final class RaidTotals {

    /** Attacks a member has per weekend without bonus attacks (verify). */
    static final int DEFAULT_ATTACK_LIMIT = 5;

    private RaidTotals() {}

    /**
     * @param attackers the members the weekend lists
     * @param clanMembers members of the clan during the weekend by tag, with their names
     */
    static List<MemberView> members(List<RaidWeekend.Member> attackers, Map<Tag, String> clanMembers) {
        List<MemberView> members = new ArrayList<>();
        for (RaidWeekend.Member attacker : attackers) {
            int limit = attacker.attackLimit() + attacker.bonusAttackLimit();
            members.add(new MemberView(
                    attacker.tag(),
                    attacker.name(),
                    attacker.attacks(),
                    limit,
                    Math.max(0, limit - attacker.attacks()),
                    attacker.capitalLoot()));
        }
        int baseLimit = attackers.stream()
                .mapToInt(RaidWeekend.Member::attackLimit)
                .max()
                .orElse(DEFAULT_ATTACK_LIMIT);
        Set<Tag> attacked = attackers.stream().map(RaidWeekend.Member::tag).collect(Collectors.toSet());
        clanMembers.forEach((tag, name) -> {
            if (!attacked.contains(tag)) {
                members.add(new MemberView(tag, name, 0, baseLimit, baseLimit, 0));
            }
        });
        members.sort(Comparator.comparingInt(MemberView::capitalLoot)
                .reversed()
                .thenComparing(Comparator.comparingInt(MemberView::attacks).reversed())
                .thenComparing(MemberView::name)
                .thenComparing(member -> member.tag().value()));
        return members;
    }

    /** Attacks still open or left unused by all members. */
    static int unusedAttacks(List<MemberView> members) {
        return members.stream().mapToInt(MemberView::unusedAttacks).sum();
    }
}
