package app.clanstats.families.internal;

import app.clanstats.clangames.ClanGamesQueries;
import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import app.clanstats.families.FamilyQueries;
import app.clanstats.wars.WarQueries;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Families from the configuration with statistics from the modules of their clans. Families are not
 * stored: changing the configuration regroups the clans, history included.
 */
@Component
@EnableConfigurationProperties(FamiliesProperties.class)
class DefaultFamilyQueries implements FamilyQueries {

    /** Clan Games events and months in a family's history. */
    static final int HISTORY_LENGTH = 12;

    /** More than the wars a clan can have in {@link #HISTORY_LENGTH} months. */
    private static final int MAX_WARS = 1_000;

    private final Families families;
    private final ClanGamesQueries clanGames;
    private final WarQueries wars;
    private final MembershipHistory memberships;
    private final Clock clock;

    DefaultFamilyQueries(
            FamiliesProperties properties,
            ClanGamesQueries clanGames,
            WarQueries wars,
            MembershipHistory memberships,
            Clock clock) {
        this.families = Families.of(properties.families() == null ? List.of() : properties.families());
        this.clanGames = clanGames;
        this.wars = wars;
        this.memberships = memberships;
        this.clock = clock;
    }

    @Override
    public List<FamilyView> families() {
        return families.all();
    }

    @Override
    public Optional<FamilyView> family(String id) {
        return families.byId(id);
    }

    @Override
    public Optional<FamilyHistoryView> history(String id) {
        return families.byId(id).map(this::history);
    }

    private FamilyHistoryView history(FamilyView family) {
        Instant now = clock.instant();
        List<YearMonth> months = FamilyTotals.months(now, HISTORY_LENGTH);
        List<List<ClanGamesQueries.ClanSeasonView>> seasons = new ArrayList<>();
        List<WarQueries.WarView> familyWars = new ArrayList<>();
        for (Tag clan : family.clans()) {
            seasons.add(clanGames.clanSeasons(clan, HISTORY_LENGTH, null));
            familyWars.addAll(wars.clanWars(clan, MAX_WARS, null, null));
        }
        List<MembersMonthView> members = new ArrayList<>();
        for (YearMonth month : months) {
            Instant at = FamilyTotals.endOf(month, now);
            List<ClanMembersView> clans = family.clans().stream()
                    .map(clan -> new ClanMembersView(
                            clan, memberships.membersAt(clan, at).map(Set::size).orElse(null)))
                    .toList();
            int total = clans.stream()
                    .map(ClanMembersView::members)
                    .filter(Objects::nonNull)
                    .mapToInt(Integer::intValue)
                    .sum();
            members.add(new MembersMonthView(month, total, clans));
        }
        return new FamilyHistoryView(
                FamilyTotals.clanGames(seasons, HISTORY_LENGTH), FamilyTotals.wars(familyWars, months), members);
    }
}
