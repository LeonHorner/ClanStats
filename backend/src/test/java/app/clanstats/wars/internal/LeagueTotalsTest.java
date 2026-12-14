package app.clanstats.wars.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.Tag;
import app.clanstats.wars.WarQueries.LeagueMemberView;
import app.clanstats.wars.WarQueries.LeagueRoundView;
import app.clanstats.wars.WarQueries.LeagueSeasonView;
import app.clanstats.wars.WarQueries.TeamView;
import app.clanstats.wars.WarQueries.WarView;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class LeagueTotalsTest {

    private static final YearMonth SEASON = YearMonth.of(2026, 12);
    private static final Tag LEADER = new Tag("#8YJ2Q");
    private static final Tag MEMBER = new Tag("#9CUV");

    private static WarView war(int round, String state, @Nullable String result, int stars) {
        Instant preparation = Instant.parse("2026-12-02T08:00:00Z").plusSeconds(86_400L * round);
        return new WarView(
                preparation,
                preparation.plusSeconds(86_400),
                preparation.plusSeconds(2 * 86_400),
                state,
                result,
                15,
                1,
                new TeamView(new Tag("#2PQ0LY"), "Example Clan", null, stars, BigDecimal.TEN),
                new TeamView(new Tag("#QQ0GG"), "Opponent Clan", null, 0, BigDecimal.ZERO),
                new LeagueRoundView(SEASON, round));
    }

    private static LeagueTotals.Participant participant(Tag tag, String name) {
        return new LeagueTotals.Participant(tag, name);
    }

    private static LeagueTotals.Attack attack(Tag attacker, int stars, String destruction) {
        return new LeagueTotals.Attack(attacker, stars, new BigDecimal(destruction));
    }

    private static final List<LeagueTotals.LeagueWar> WARS = List.of(
            new LeagueTotals.LeagueWar(
                    war(1, "ended", "win", 5),
                    List.of(participant(LEADER, "Old Name"), participant(MEMBER, "Member Example")),
                    List.of(attack(LEADER, 3, "100"), attack(MEMBER, 2, "75.5"))),
            new LeagueTotals.LeagueWar(
                    war(2, "ended", "lose", 2),
                    List.of(participant(LEADER, "Leader Example"), participant(MEMBER, "Member Example")),
                    List.of(attack(MEMBER, 2, "80"))),
            new LeagueTotals.LeagueWar(
                    war(3, "ended", "tie", 3),
                    List.of(participant(LEADER, "Leader Example")),
                    List.of(attack(LEADER, 3, "100"))),
            new LeagueTotals.LeagueWar(
                    war(4, "in_war", null, 0),
                    List.of(participant(LEADER, "Leader Example"), participant(MEMBER, "Member Example")),
                    List.of()));

    @Test
    void season_sumsResultsStarsAndAttacks() {
        assertThat(LeagueTotals.season(SEASON, "in_war", WARS))
                .isEqualTo(new LeagueSeasonView(SEASON, "in_war", 4, 1, 1, 1, 10, 4, 1));
    }

    @Test
    void season_countsUnusedAttacksAsMissedOnlyInEndedWars() {
        var running = List.of(WARS.get(3));

        assertThat(LeagueTotals.season(SEASON, "in_war", running).missedAttacks())
                .isZero();
    }

    @Test
    void season_withoutWars_isAllZero() {
        assertThat(LeagueTotals.season(SEASON, "preparation", List.of()))
                .isEqualTo(new LeagueSeasonView(SEASON, "preparation", 0, 0, 0, 0, 0, 0, 0));
    }

    @Test
    void members_sumTheirWarsWithTheLatestNameBestFirst() {
        assertThat(LeagueTotals.members(WARS))
                .containsExactly(
                        new LeagueMemberView(LEADER, "Leader Example", 4, 2, 1, 6, new BigDecimal("200")),
                        new LeagueMemberView(MEMBER, "Member Example", 3, 2, 0, 4, new BigDecimal("155.5")));
    }

    @Test
    void members_withEqualStars_areOrderedByDestructionThenName() {
        var wars = List.of(new LeagueTotals.LeagueWar(
                war(1, "ended", "win", 6),
                List.of(
                        participant(new Tag("#QQ"), "Zed"),
                        participant(new Tag("#RR"), "Amy"),
                        participant(new Tag("#GG"), "Bob")),
                List.of(
                        attack(new Tag("#QQ"), 2, "90"),
                        attack(new Tag("#RR"), 2, "80"),
                        attack(new Tag("#GG"), 2, "80"))));

        assertThat(LeagueTotals.members(wars))
                .extracting(LeagueMemberView::name)
                .containsExactly("Zed", "Amy", "Bob");
    }
}
