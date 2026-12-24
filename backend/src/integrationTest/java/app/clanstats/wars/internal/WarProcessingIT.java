package app.clanstats.wars.internal;

import static app.clanstats.jooq.Tables.WARS;
import static app.clanstats.jooq.Tables.WAR_ATTACKS;
import static app.clanstats.jooq.Tables.WAR_PARTICIPANTS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.CurrentWarSnapshotStored;
import app.clanstats.collector.IncompleteSnapshotsException;
import app.clanstats.collector.cocapi.ApiResponse;
import app.clanstats.collector.snapshots.SnapshotPartitions;
import app.clanstats.collector.snapshots.SnapshotStore;
import app.clanstats.wars.WarQueries;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(IntegrationTestConfiguration.class)
class WarProcessingIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag OPPONENT = new Tag("#YYLQ2");
    private static final Instant PREPARATION = Instant.parse("2026-12-12T13:00:00Z");
    private static final Instant IN_WAR = Instant.parse("2026-12-13T18:00:00Z");
    private static final Instant ENDED = Instant.parse("2026-12-14T12:01:00Z");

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

    /** The preparation fixture belongs to another war; this one matches the in-war and ended fixtures. */
    private static String preparationOfTheWar() {
        return Fixtures.read("currentwar-preparation.json")
                .replace("20261213T110000.000Z", "20261212T120000.000Z")
                .replace("20261214T110000.000Z", "20261213T120000.000Z")
                .replace("20261215T110000.000Z", "20261214T120000.000Z");
    }

    private void observe(Instant at, String payload) {
        processor.process(new CurrentWarSnapshotStored(snapshotIds++, CLAN, at, payload));
    }

    private List<Record> wars() {
        return List.copyOf(dsl.select(
                        WARS.STATE,
                        WARS.WINNER,
                        WARS.CLAN_1_STARS,
                        WARS.CLAN_2_STARS,
                        WARS.CLAN_1_DESTRUCTION,
                        WARS.CLAN_2_TAG,
                        WARS.PREPARATION_START_TIME)
                .from(WARS)
                .orderBy(WARS.PREPARATION_START_TIME)
                .fetch());
    }

    private List<Record> attacks() {
        return List.copyOf(
                dsl.select(WAR_ATTACKS.ATTACK_ORDER, WAR_ATTACKS.CLAN_TAG, WAR_ATTACKS.ATTACKER_TAG, WAR_ATTACKS.STARS)
                        .from(WAR_ATTACKS)
                        .orderBy(WAR_ATTACKS.ATTACK_ORDER)
                        .fetch());
    }

    @Test
    void preparation_storesTheWarWithoutAttacks() {
        observe(PREPARATION, preparationOfTheWar());

        assertThat(wars())
                .extracting(r -> r.get(WARS.STATE), r -> r.get(WARS.WINNER), r -> r.get(WARS.CLAN_2_TAG))
                .containsExactly(tuple("preparation", null, "#YYLQ2"));
        assertThat(attacks()).isEmpty();
    }

    @Test
    void warInProgress_storesParticipantsAttacksAndClanStatistics() {
        observe(PREPARATION, preparationOfTheWar());
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));

        assertThat(wars())
                .extracting(
                        r -> r.get(WARS.STATE),
                        r -> r.get(WARS.CLAN_1_STARS),
                        r -> r.get(WARS.CLAN_2_STARS),
                        r -> r.get(WARS.CLAN_1_DESTRUCTION))
                .containsExactly(tuple("in_war", 3, 2, new BigDecimal("50.000")));
        assertThat(dsl.select(WAR_PARTICIPANTS.CLAN_TAG, WAR_PARTICIPANTS.PLAYER_TAG, WAR_PARTICIPANTS.MAP_POSITION)
                        .from(WAR_PARTICIPANTS)
                        .fetch())
                .extracting(r -> r.value1(), r -> r.value2(), r -> r.value3())
                .containsExactlyInAnyOrder(
                        tuple("#2PQ0LY", "#8YJ2Q", 1),
                        tuple("#2PQ0LY", "#9CUV", 2),
                        tuple("#YYLQ2", "#QQ0GG", 1),
                        tuple("#YYLQ2", "#RRJJ", 2));
        assertThat(attacks())
                .extracting(r -> r.get(WAR_ATTACKS.ATTACK_ORDER), r -> r.get(WAR_ATTACKS.CLAN_TAG))
                .containsExactly(tuple(1, "#2PQ0LY"), tuple(2, "#YYLQ2"));
    }

    @Test
    void endedWar_storesTheFinalStateAndResult() {
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));
        observe(ENDED, Fixtures.read("currentwar-ended.json"));

        assertThat(wars())
                .extracting(r -> r.get(WARS.STATE), r -> r.get(WARS.WINNER), r -> r.get(WARS.CLAN_1_STARS))
                .containsExactly(tuple("ended", "clan_1", 5));
        assertThat(attacks()).hasSize(3);
    }

    @Test
    void sameSnapshotTwice_changesNothing() {
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));
        var before = List.of(wars(), attacks());

        processor.process(new CurrentWarSnapshotStored(99, CLAN, IN_WAR, Fixtures.read("currentwar-in-war.json")));

        assertThat(List.of(wars(), attacks())).isEqualTo(before);
        assertThat(dsl.fetchCount(WAR_PARTICIPANTS)).isEqualTo(4);
    }

    @Test
    void olderSnapshot_doesNotOverwriteTheFinalState() {
        observe(ENDED, Fixtures.read("currentwar-ended.json"));

        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));

        assertThat(wars()).extracting(r -> r.get(WARS.STATE)).containsExactly("ended");
    }

    @Test
    void missedEnd_marksThePreviousWarAsEndedWithUnknownResult() {
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));

        observe(
                Instant.parse("2026-12-15T12:00:00Z"),
                Fixtures.read("currentwar-preparation.json")
                        .replace("20261215T110000.000Z", "20261217T110000.000Z")
                        .replace("20261214T110000.000Z", "20261216T110000.000Z")
                        .replace("20261213T110000.000Z", "20261215T110000.000Z"));

        assertThat(wars())
                .extracting(r -> r.get(WARS.STATE), r -> r.get(WARS.WINNER), r -> r.get(WARS.CLAN_1_STARS))
                .containsExactly(tuple("ended", null, 3), tuple("preparation", null, 0));
    }

    @Test
    void notInWar_storesNothing() {
        observe(IN_WAR, Fixtures.read("currentwar-not-in-war.json"));

        assertThat(wars()).isEmpty();
    }

    @Test
    void recompute_fromRawSnapshots_reproducesTheWars() {
        partitions.ensure(PREPARATION);
        record Stored(Instant at, String body) {}
        for (var stored : List.of(
                new Stored(PREPARATION, preparationOfTheWar()),
                new Stored(IN_WAR, Fixtures.read("currentwar-in-war.json")),
                new Stored(ENDED, Fixtures.read("currentwar-ended.json")))) {
            snapshots.store("current_war", CLAN, new ApiResponse.Success(200, stored.body(), stored.at(), null));
            observe(stored.at(), stored.body());
        }
        var processed = List.of(wars(), attacks());
        dsl.deleteFrom(WAR_ATTACKS).execute();
        dsl.update(WARS).set(WARS.STATE, "in_war").setNull(WARS.WINNER).execute();

        processor.recompute(PREPARATION.minusSeconds(3600 * 24), ENDED);

        assertThat(List.of(wars(), attacks())).isEqualTo(processed);
    }

    @Test
    void recompute_ofWarsWithoutStoredSnapshots_refusesAndKeepsThem() {
        observe(PREPARATION, preparationOfTheWar());
        observe(ENDED, Fixtures.read("currentwar-ended.json"));
        var processed = List.of(wars(), attacks());

        assertThatThrownBy(() -> processor.recompute(PREPARATION.minusSeconds(3600 * 24), ENDED))
                .isInstanceOf(IncompleteSnapshotsException.class);
        assertThat(List.of(wars(), attacks())).isEqualTo(processed);
        assertThat(wars()).hasSize(1);
    }

    @Test
    void warOfTwoTrackedClans_isStoredOnce() {
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));
        processor.process(
                new CurrentWarSnapshotStored(snapshotIds++, OPPONENT, ENDED, Fixtures.read("currentwar-ended.json")));

        assertThat(wars()).extracting(r -> r.get(WARS.STATE)).containsExactly("ended");
        assertThat(attacks()).hasSize(3);
        assertThat(dsl.fetchCount(WAR_PARTICIPANTS)).isEqualTo(4);
    }

    @Test
    void warOfTwoTrackedClans_isReadFromTheSideOfEachClan() {
        observe(ENDED, Fixtures.read("currentwar-ended.json"));
        processor.process(
                new CurrentWarSnapshotStored(snapshotIds++, OPPONENT, ENDED, Fixtures.read("currentwar-ended.json")));

        var own = queries.clanWars(CLAN, 10, null, null).getFirst();
        var theirs = queries.clanWars(OPPONENT, 10, null, null).getFirst();

        assertThat(own.result()).isEqualTo("win");
        assertThat(own.clan().tag()).isEqualTo(CLAN);
        assertThat(own.clan().stars()).isEqualTo(5);
        assertThat(theirs.result()).isEqualTo("lose");
        assertThat(theirs.clan().tag()).isEqualTo(OPPONENT);
        assertThat(theirs.opponent().tag()).isEqualTo(CLAN);
        assertThat(theirs.opponent().stars()).isEqualTo(5);
        assertThat(theirs.clan().stars()).isEqualTo(own.opponent().stars());
        assertThat(theirs.clan().destruction()).isEqualTo(own.opponent().destruction());
    }

    @Test
    void warDetails_ofTheOtherClan_listItsMembersFirstAsItsOwn() {
        observe(IN_WAR, Fixtures.read("currentwar-in-war.json"));
        processor.process(
                new CurrentWarSnapshotStored(snapshotIds++, OPPONENT, IN_WAR, Fixtures.read("currentwar-in-war.json")));

        var war = queries.war(OPPONENT, Instant.parse("2026-12-12T12:00:00Z")).orElseThrow();

        assertThat(war.participants())
                .extracting(p -> p.side(), p -> p.tag().value())
                .containsExactly(
                        tuple("clan", "#QQ0GG"),
                        tuple("clan", "#RRJJ"),
                        tuple("opponent", "#8YJ2Q"),
                        tuple("opponent", "#9CUV"));
    }

    @Test
    void playerWars_ofAMemberOfTheOtherClan_areFromTheirSide() {
        observe(ENDED, Fixtures.read("currentwar-ended.json"));
        processor.process(
                new CurrentWarSnapshotStored(snapshotIds++, OPPONENT, ENDED, Fixtures.read("currentwar-ended.json")));

        assertThat(queries.playerWars(new Tag("#RRJJ"), 10, null))
                .extracting(w -> w.war().clan().tag(), w -> w.war().result())
                .containsExactly(tuple(OPPONENT, "lose"));
        assertThat(queries.playerWars(new Tag("#8YJ2Q"), 10, null))
                .extracting(w -> w.war().clan().tag(), w -> w.war().result())
                .containsExactly(tuple(CLAN, "win"));
    }
}
