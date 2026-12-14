package app.clanstats.wars.internal;

import app.clanstats.coc.Tag;
import app.clanstats.wars.WarQueries.LeagueMemberView;
import app.clanstats.wars.WarQueries.LeagueSeasonView;
import app.clanstats.wars.WarQueries.WarView;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sums up a clan's wars of one Clan War League season. Attacks a participant did not use count as
 * missed only once the war has ended; while it runs, they can still be used.
 */
final class LeagueTotals {

    /** A league war with the clan's participants and their attacks. */
    record LeagueWar(WarView war, List<Participant> participants, List<Attack> attacks) {}

    record Participant(Tag tag, String name) {}

    record Attack(Tag attacker, int stars, BigDecimal destruction) {}

    private LeagueTotals() {}

    static LeagueSeasonView season(YearMonth season, String state, List<LeagueWar> wars) {
        int wins = 0;
        int losses = 0;
        int ties = 0;
        int stars = 0;
        int attacks = 0;
        int missed = 0;
        for (LeagueWar war : wars) {
            String result = war.war().result();
            wins += "win".equals(result) ? 1 : 0;
            losses += "lose".equals(result) ? 1 : 0;
            ties += "tie".equals(result) ? 1 : 0;
            stars += war.war().clan().stars();
            attacks += war.attacks().size();
            for (Participant participant : war.participants()) {
                missed += missed(war, participant.tag());
            }
        }
        return new LeagueSeasonView(season, state, wars.size(), wins, losses, ties, stars, attacks, missed);
    }

    /** Members in the order of their stars, then destruction, then name. */
    static List<LeagueMemberView> members(List<LeagueWar> wars) {
        Map<Tag, LeagueMemberView> members = new LinkedHashMap<>();
        for (LeagueWar war : wars) {
            for (Participant participant : war.participants()) {
                List<Attack> own = war.attacks().stream()
                        .filter(attack -> attack.attacker().equals(participant.tag()))
                        .toList();
                var current = new LeagueMemberView(
                        participant.tag(),
                        participant.name(),
                        1,
                        own.size(),
                        missed(war, participant.tag()),
                        own.stream().mapToInt(Attack::stars).sum(),
                        own.stream().map(Attack::destruction).reduce(BigDecimal.ZERO, BigDecimal::add));
                members.merge(participant.tag(), current, LeagueTotals::add);
            }
        }
        return members.values().stream()
                .sorted(Comparator.comparingInt(LeagueMemberView::stars)
                        .reversed()
                        .thenComparing(LeagueMemberView::destruction, Comparator.reverseOrder())
                        .thenComparing(LeagueMemberView::name))
                .toList();
    }

    private static int missed(LeagueWar war, Tag participant) {
        if (!"ended".equals(war.war().state())) {
            return 0;
        }
        long used = war.attacks().stream()
                .filter(attack -> attack.attacker().equals(participant))
                .count();
        return (int) Math.max(0, war.war().attacksPerMember() - used);
    }

    /** Adds a later war to the earlier totals; the name is the latest one. */
    private static LeagueMemberView add(LeagueMemberView earlier, LeagueMemberView later) {
        return new LeagueMemberView(
                later.tag(),
                later.name(),
                earlier.wars() + later.wars(),
                earlier.attacks() + later.attacks(),
                earlier.missedAttacks() + later.missedAttacks(),
                earlier.stars() + later.stars(),
                earlier.destruction().add(later.destruction()));
    }
}
