package app.clanstats.families.internal;

import app.clanstats.clangames.ClanGamesQueries.ClanSeasonView;
import app.clanstats.families.FamilyQueries.ClanGamesView;
import app.clanstats.families.FamilyQueries.WarMonthView;
import app.clanstats.wars.WarQueries.WarView;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sums the statistics of a family's clans. Months are UTC calendar months. */
final class FamilyTotals {

    private FamilyTotals() {}

    /** The last {@code count} months up to the month of {@code now}, newest first. */
    static List<YearMonth> months(Instant now, int count) {
        YearMonth current = YearMonth.from(now.atOffset(ZoneOffset.UTC));
        List<YearMonth> months = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            months.add(current.minusMonths(i));
        }
        return months;
    }

    /** The moment a month's member count refers to: its end, or {@code now} for a month not over yet. */
    static Instant endOf(YearMonth month, Instant now) {
        Instant end = month.plusMonths(1).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return end.isAfter(now) ? now : end;
    }

    /** Clan Games seasons of all clans summed per event, newest first, at most {@code limit}. */
    static List<ClanGamesView> clanGames(Collection<List<ClanSeasonView>> seasonsPerClan, int limit) {
        Map<Instant, ClanGamesView> events = new LinkedHashMap<>();
        for (List<ClanSeasonView> seasons : seasonsPerClan) {
            for (ClanSeasonView season : seasons) {
                var current = new ClanGamesView(
                        season.event().start(),
                        season.event().end(),
                        season.totalPoints(),
                        season.participants(),
                        season.playersAtCap());
                events.merge(season.event().start(), current, FamilyTotals::add);
            }
        }
        return events.values().stream()
                .sorted(Comparator.comparing(ClanGamesView::eventStart).reversed())
                .limit(limit)
                .toList();
    }

    /**
     * Ended wars of all clans counted per month of their preparation start, for the given months. A war
     * between two clans of the family counts for each of them, as a win and a loss.
     */
    static List<WarMonthView> wars(Collection<WarView> wars, List<YearMonth> months) {
        Map<YearMonth, int[]> counts = new LinkedHashMap<>();
        months.forEach(month -> counts.put(month, new int[4]));
        for (WarView war : wars) {
            int[] count = counts.get(YearMonth.from(war.preparationStartTime().atOffset(ZoneOffset.UTC)));
            if (count == null || !"ended".equals(war.state())) {
                continue;
            }
            count[0]++;
            String result = war.result();
            if ("win".equals(result)) {
                count[1]++;
            } else if ("lose".equals(result)) {
                count[2]++;
            } else if ("tie".equals(result)) {
                count[3]++;
            }
        }
        return counts.entrySet().stream()
                .map(e -> new WarMonthView(
                        e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .toList();
    }

    private static ClanGamesView add(ClanGamesView a, ClanGamesView b) {
        return new ClanGamesView(
                a.eventStart(),
                a.eventEnd(),
                a.totalPoints() + b.totalPoints(),
                a.participants() + b.participants(),
                a.playersAtCap() + b.playersAtCap());
    }
}
