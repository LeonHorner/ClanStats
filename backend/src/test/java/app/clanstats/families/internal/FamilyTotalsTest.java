package app.clanstats.families.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.ClanGamesQueries.ClanSeasonView;
import app.clanstats.clangames.ClanGamesQueries.EventView;
import app.clanstats.coc.Tag;
import app.clanstats.families.FamilyQueries.ClanGamesView;
import app.clanstats.families.FamilyQueries.WarMonthView;
import app.clanstats.wars.WarQueries.TeamView;
import app.clanstats.wars.WarQueries.WarView;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class FamilyTotalsTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
    private static final EventView NOVEMBER =
            new EventView(Instant.parse("2026-11-22T08:00:00Z"), Instant.parse("2026-11-28T08:00:00Z"), 10_000);
    private static final EventView DECEMBER =
            new EventView(Instant.parse("2026-12-22T08:00:00Z"), Instant.parse("2026-12-28T08:00:00Z"), 4_000);

    private static WarView war(String preparation, String state, @Nullable String result) {
        Instant start = Instant.parse(preparation);
        return new WarView(
                start,
                start.plusSeconds(86_400),
                start.plusSeconds(2 * 86_400),
                state,
                result,
                15,
                2,
                new TeamView(new Tag("#2PQ0LY"), "Example Clan", null, 0, BigDecimal.ZERO),
                new TeamView(new Tag("#QQ0GG"), "Opponent Clan", null, 0, BigDecimal.ZERO),
                null);
    }

    @Test
    void months_areTheLastMonthsNewestFirst() {
        assertThat(FamilyTotals.months(NOW, 3))
                .containsExactly(YearMonth.of(2026, 12), YearMonth.of(2026, 11), YearMonth.of(2026, 10));
    }

    @Test
    void endOf_aPastMonth_isTheStartOfTheNext() {
        assertThat(FamilyTotals.endOf(YearMonth.of(2026, 11), NOW)).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void endOf_theCurrentMonth_isNow() {
        assertThat(FamilyTotals.endOf(YearMonth.of(2026, 12), NOW)).isEqualTo(NOW);
    }

    @Test
    void clanGames_sumTheClansPerEventNewestFirst() {
        var main = List.of(new ClanSeasonView(DECEMBER, 40_000, 20, 5), new ClanSeasonView(NOVEMBER, 90_000, 30, 7));
        var feeder = List.of(new ClanSeasonView(NOVEMBER, 10_000, 8, 0));

        assertThat(FamilyTotals.clanGames(List.of(feeder, main), 12))
                .containsExactly(
                        new ClanGamesView(DECEMBER.start(), DECEMBER.end(), 40_000, 20, 5),
                        new ClanGamesView(NOVEMBER.start(), NOVEMBER.end(), 100_000, 38, 7));
    }

    @Test
    void clanGames_areLimitedToTheNewestEvents() {
        var seasons = List.of(new ClanSeasonView(DECEMBER, 1, 1, 0), new ClanSeasonView(NOVEMBER, 1, 1, 0));

        assertThat(FamilyTotals.clanGames(List.of(seasons), 1))
                .extracting(ClanGamesView::eventStart)
                .containsExactly(DECEMBER.start());
    }

    @Test
    void wars_countEndedWarsAndResultsPerMonth() {
        var wars = List.of(
                war("2026-12-01T12:00:00Z", "ended", "win"),
                war("2026-12-05T12:00:00Z", "ended", "lose"),
                war("2026-12-09T12:00:00Z", "ended", "tie"),
                war("2026-12-12T12:00:00Z", "ended", null),
                war("2026-12-14T12:00:00Z", "in_war", null),
                war("2026-11-30T23:00:00Z", "ended", "win"),
                war("2026-09-01T12:00:00Z", "ended", "win"));

        assertThat(FamilyTotals.wars(
                        wars, List.of(YearMonth.of(2026, 12), YearMonth.of(2026, 11), YearMonth.of(2026, 10))))
                .containsExactly(
                        new WarMonthView(YearMonth.of(2026, 12), 4, 1, 1, 1),
                        new WarMonthView(YearMonth.of(2026, 11), 1, 1, 0, 0),
                        new WarMonthView(YearMonth.of(2026, 10), 0, 0, 0, 0));
    }

    @Test
    void wars_withAnUnknownResult_countOnlyAsWars() {
        var wars = List.of(war("2026-12-01T12:00:00Z", "ended", null));

        assertThat(FamilyTotals.wars(wars, List.of(YearMonth.of(2026, 12))))
                .containsExactly(new WarMonthView(YearMonth.of(2026, 12), 1, 0, 0, 0));
    }
}
