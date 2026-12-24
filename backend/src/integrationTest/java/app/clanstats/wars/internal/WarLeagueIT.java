package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_GROUPS;
import static app.clanstats.jooq.Tables.CLAN_WAR_LEAGUE_ROUNDS;
import static app.clanstats.jooq.Tables.WARS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.LeagueGroupSnapshotStored;
import app.clanstats.collector.LeagueWarSnapshotStored;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import app.clanstats.wars.WarQueries;
import app.clanstats.wars.WarQueries.LeagueSeasonView;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Clan War League groups and wars from snapshots to the stored wars and the season totals. */
@SpringBootTest
@Import(IntegrationTestConfiguration.class)
class WarLeagueIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final YearMonth SEASON = YearMonth.of(2026, 12);
    private static final Instant FIRST_PREPARATION = Instant.parse("2026-12-02T08:00:00Z");
    private static final String ROUND_SUFFIXES = "289PYLQ";
    private static final DateTimeFormatter COC_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);

    @Autowired
    private WarProcessor processor;

    @Autowired
    private WarQueries queries;

    @Autowired
    private SnapshotStore snapshots;

    @Autowired
    private SnapshotPartitions partitions;

    @Autowired
    private DSLContext dsl;

    private long snapshotIds = 1;

    /** The war tag of the clan's own war in a round (1 to 7). */
    private static Tag ownWar(int round) {
        return new Tag("#2Y0JQ" + ROUND_SUFFIXES.charAt(round - 1));
    }

    /** The war tag of the other war in a round, between two other clans of the group. */
    private static Tag otherWar(int round) {
        return new Tag("#2Y0JR" + ROUND_SUFFIXES.charAt(round - 1));
    }

    private static Instant preparation(int round) {
        return FIRST_PREPARATION.plus(Duration.ofDays(round - 1L));
    }

    /** A group whose first {@code setUp} rounds have wars; later rounds list placeholders. */
    private static String group(String state, int setUp) {
        List<String> rounds = new ArrayList<>();
        for (int round = 1; round <= 7; round++) {
            rounds.add(
                    round <= setUp
                            ? "{\"warTags\":[\"%s\",\"%s\"]}".formatted(ownWar(round), otherWar(round))
                            : "{\"warTags\":[\"#0\",\"#0\"]}");
        }
        return """
                {"state":"%s","season":"2026-12",
                 "clans":[{"tag":"#2PQ0LY","name":"Example Clan","badgeUrls":{}},
                          {"tag":"#QQ0GG","name":"Opponent Clan","badgeUrls":{}}],
                 "rounds":[%s]}""".formatted(state, String.join(",", rounds));
    }

    /** The clan's war of a round, based on the league war fixture. */
    private static String war(int round, String state) {
        Instant preparation = preparation(round);
        return Fixtures.read("leaguewar.json")
                .replace("warEnded", state)
                .replace("20261204T080000.000Z", "{end}")
                .replace("20261203T080000.000Z", "{start}")
                .replace("20261202T080000.000Z", COC_TIME.format(preparation))
                .replace("{start}", COC_TIME.format(preparation.plus(Duration.ofDays(1))))
                .replace("{end}", COC_TIME.format(preparation.plus(Duration.ofDays(2))));
    }

    private void observeGroup(Instant at, String body) {
        processor.process(new LeagueGroupSnapshotStored(snapshotIds++, CLAN, at, body));
    }

    private void observeWar(Instant at, Tag warTag, String body) {
        processor.process(new LeagueWarSnapshotStored(snapshotIds++, warTag, at, body));
    }

    private List<Record> wars() {
        return List.copyOf(dsl.select(WARS.LEAGUE_ROUND, WARS.WAR_TAG, WARS.STATE, WARS.WINNER, WARS.ATTACKS_PER_MEMBER)
                .from(WARS)
                .orderBy(WARS.PREPARATION_START_TIME)
                .fetch());
    }

    @Test
    void fullLeagueWeek_storesEveryRoundWithSeasonAndRound() {
        observeGroup(preparation(1), group("preparation", 1));
        for (int round = 1; round <= 7; round++) {
            observeGroup(preparation(round), group("inWar", round));
            observeWar(preparation(round).plus(Duration.ofDays(2)), ownWar(round), war(round, "warEnded"));
        }
        observeGroup(preparation(7).plus(Duration.ofDays(2)), group("ended", 7));

        assertThat(wars())
                .extracting(r -> r.get(WARS.LEAGUE_ROUND), r -> r.get(WARS.WAR_TAG))
                .containsExactly(
                        tuple(1, ownWar(1).value()),
                        tuple(2, ownWar(2).value()),
                        tuple(3, ownWar(3).value()),
                        tuple(4, ownWar(4).value()),
                        tuple(5, ownWar(5).value()),
                        tuple(6, ownWar(6).value()),
                        tuple(7, ownWar(7).value()));
        assertThat(wars())
                .extracting(r -> r.get(WARS.STATE), r -> r.get(WARS.WINNER), r -> r.get(WARS.ATTACKS_PER_MEMBER))
                .containsOnly(tuple("ended", "clan_1", 1));
        assertThat(queries.leagueSeasons(CLAN))
                .containsExactly(new LeagueSeasonView(SEASON, "ended", 7, 7, 0, 0, 21, 7, 7));
    }

    @Test
    void fullLeagueWeek_listsEachMembersAttacksAndMissedAttacks() {
        observeGroup(preparation(7), group("ended", 7));
        for (int round = 1; round <= 7; round++) {
            observeWar(preparation(round).plus(Duration.ofDays(2)), ownWar(round), war(round, "warEnded"));
        }

        var season = queries.leagueSeason(CLAN, SEASON).orElseThrow();

        assertThat(season.wars())
                .extracting(war -> war.league())
                .containsExactly(
                        new WarQueries.LeagueRoundView(SEASON, 1),
                        new WarQueries.LeagueRoundView(SEASON, 2),
                        new WarQueries.LeagueRoundView(SEASON, 3),
                        new WarQueries.LeagueRoundView(SEASON, 4),
                        new WarQueries.LeagueRoundView(SEASON, 5),
                        new WarQueries.LeagueRoundView(SEASON, 6),
                        new WarQueries.LeagueRoundView(SEASON, 7));
        assertThat(season.members())
                .extracting(
                        WarQueries.LeagueMemberView::tag,
                        WarQueries.LeagueMemberView::wars,
                        WarQueries.LeagueMemberView::attacks,
                        WarQueries.LeagueMemberView::missedAttacks,
                        WarQueries.LeagueMemberView::stars)
                .containsExactly(tuple(new Tag("#8YJ2Q"), 7, 7, 0, 21), tuple(new Tag("#9CUV"), 7, 0, 7, 0));
    }

    @Test
    void groupInPreparation_storesOnlyTheRoundsSetUp() {
        observeGroup(preparation(1), group("preparation", 1));

        assertThat(dsl.select(CLAN_WAR_LEAGUE_ROUNDS.ROUND, CLAN_WAR_LEAGUE_ROUNDS.WAR_TAG)
                        .from(CLAN_WAR_LEAGUE_ROUNDS)
                        .fetch())
                .extracting(r -> r.value1(), r -> r.value2())
                .containsExactlyInAnyOrder(
                        tuple(1, ownWar(1).value()), tuple(1, otherWar(1).value()));
        assertThat(dsl.select(CLAN_WAR_LEAGUE_GROUPS.SEASON, CLAN_WAR_LEAGUE_GROUPS.STATE)
                        .from(CLAN_WAR_LEAGUE_GROUPS)
                        .fetchSingle())
                .extracting(r -> r.value1(), r -> r.value2())
                .containsExactly("2026-12", "preparation");
    }

    @Test
    void roundInPreparation_isStoredWithoutMissedAttacks() {
        observeGroup(preparation(1), group("preparation", 1));

        observeWar(preparation(1), ownWar(1), war(1, "preparation"));

        assertThat(wars())
                .extracting(r -> r.get(WARS.LEAGUE_ROUND), r -> r.get(WARS.STATE))
                .containsExactly(tuple(1, "preparation"));
        assertThat(queries.leagueSeasons(CLAN))
                .containsExactly(new LeagueSeasonView(SEASON, "preparation", 1, 0, 0, 0, 3, 1, 0));
    }

    @Test
    void warOfOtherClansInTheGroup_isNotStored() {
        observeGroup(preparation(1), group("inWar", 1));

        observeWar(preparation(1), otherWar(1), war(1, "inWar").replace("#2PQ0LY", "#YYLQ2"));

        assertThat(wars()).isEmpty();
    }

    @Test
    void warFetchedBeforeItsGroup_isSkipped() {
        observeWar(preparation(1), ownWar(1), war(1, "inWar"));

        assertThat(wars()).isEmpty();
    }

    @Test
    void groupOfAnotherSeasonOrClan_doesNotAssignTheWar() {
        observeGroup(preparation(1), group("inWar", 1).replace("\"#2PQ0LY\"", "\"#YYLQ2\""));

        assertThat(dsl.fetchCount(CLAN_WAR_LEAGUE_GROUPS)).isZero();
    }

    @Test
    void olderGroupSnapshot_doesNotOverwriteTheState() {
        observeGroup(preparation(7), group("ended", 7));

        observeGroup(preparation(1), group("inWar", 1));

        String state = dsl.select(CLAN_WAR_LEAGUE_GROUPS.STATE)
                .from(CLAN_WAR_LEAGUE_GROUPS)
                .fetchSingle()
                .value1();
        assertThat(state).isEqualTo("ended");
    }

    @Test
    void regularWarAfterALeagueWar_doesNotEndTheLeagueWar() {
        observeGroup(preparation(1), group("inWar", 1));
        observeWar(preparation(1).plus(Duration.ofDays(1)), ownWar(1), war(1, "inWar"));

        processor.process(new CurrentWarSnapshotStored(
                snapshotIds++, CLAN, preparation(5), Fixtures.read("currentwar-preparation.json")));

        assertThat(wars())
                .extracting(r -> r.get(WARS.LEAGUE_ROUND), r -> r.get(WARS.STATE))
                .containsExactly(tuple(1, "in_war"), tuple(null, "preparation"));
    }

    @Test
    void recompute_fromRawSnapshots_reproducesTheLeagueWars() {
        partitions.ensure(FIRST_PREPARATION);
        snapshots.store("league_group", CLAN, new ApiResponse.Success(200, group("inWar", 2), preparation(2), null));
        observeGroup(preparation(2), group("inWar", 2));
        for (int round = 1; round <= 2; round++) {
            Instant at = preparation(round).plus(Duration.ofDays(2));
            snapshots.store(
                    "league_war", ownWar(round), new ApiResponse.Success(200, war(round, "warEnded"), at, null));
            observeWar(at, ownWar(round), war(round, "warEnded"));
        }
        var processed = wars();
        dsl.update(WARS).set(WARS.STATE, "in_war").setNull(WARS.WINNER).execute();

        processor.recompute(FIRST_PREPARATION, preparation(3));

        assertThat(wars()).isEqualTo(processed).hasSize(2);
    }

    @Test
    void leagueWarOfTwoTrackedClans_isStoredOnceAndCountsForBoth() {
        observeGroup(preparation(1), group("inWar", 1));
        processor.process(
                new LeagueGroupSnapshotStored(snapshotIds++, new Tag("#QQ0GG"), preparation(1), group("inWar", 1)));

        observeWar(preparation(3), ownWar(1), war(1, "warEnded"));

        assertThat(wars()).extracting(r -> r.get(WARS.LEAGUE_ROUND)).containsExactly(1);
        assertThat(queries.leagueSeasons(CLAN))
                .extracting(LeagueSeasonView::wins, LeagueSeasonView::losses)
                .containsExactly(tuple(1, 0));
        assertThat(queries.leagueSeasons(new Tag("#QQ0GG")))
                .extracting(LeagueSeasonView::wins, LeagueSeasonView::losses)
                .containsExactly(tuple(0, 1));
    }
}
