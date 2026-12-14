package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.clanstats.Fixtures;
import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.coc.Tag;
import app.clanstats.collector.ClanSnapshotStored;
import app.clanstats.collector.PlayerSnapshotStored;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.jooq.Record4;
import org.jooq.Result;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;

@JooqTest
@Import({IntegrationTestConfiguration.class, ClanRepository.class, SnapshotProcessor.class})
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
class ClanSnapshotProcessingIT {

    private static final Instant T1 = Instant.parse("2026-12-13T12:00:00Z");
    private static final Instant T2 = T1.plusSeconds(1800);
    private static final Tag CLAN = new Tag("#2PQ0LY");

    @Autowired
    private SnapshotProcessor processor;

    @Autowired
    private DSLContext dsl;

    private static ClanSnapshotStored clanSnapshot(Instant fetchedAt, String payload) {
        return new ClanSnapshotStored(1, CLAN, fetchedAt, payload);
    }

    private static String clanWith(String members) {
        return """
                {"tag":"#2PQ0LY","name":"Example Clan","memberList":[%s]}""".formatted(members);
    }

    private static String member(String tag, String role) {
        return """
                {"tag":"%s","name":"Member %s","role":"%s","townHallLevel":12}""".formatted(tag, tag, role);
    }

    private Result<Record4<String, String, OffsetDateTime, OffsetDateTime>> memberships() {
        return dsl.select(PLAYERS.TAG, CLAN_MEMBERSHIPS.ROLE, CLAN_MEMBERSHIPS.JOINED_AT, CLAN_MEMBERSHIPS.LEFT_AT)
                .from(CLAN_MEMBERSHIPS)
                .join(PLAYERS)
                .on(PLAYERS.ID.eq(CLAN_MEMBERSHIPS.PLAYER_ID))
                .orderBy(PLAYERS.TAG, CLAN_MEMBERSHIPS.JOINED_AT)
                .fetch();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    @Test
    void clanSnapshot_storesClanPlayersAndMemberships() {
        processor.process(clanSnapshot(T1, Fixtures.read("clan.json")));

        var clan = dsl.selectFrom(CLANS).fetchSingle();
        assertThat(clan.getTag()).isEqualTo("#2PQ0LY");
        assertThat(clan.getName()).isEqualTo("Example Clan");
        assertThat(clan.getBadgeUrl()).isEqualTo("https://example.test/badges/200/example.png");
        assertThat(dsl.select(PLAYERS.TAG, PLAYERS.NAME, PLAYERS.TOWN_HALL_LEVEL)
                        .from(PLAYERS)
                        .fetch())
                .extracting(r -> r.value1(), r -> r.value2(), r -> r.value3())
                .containsExactlyInAnyOrder(
                        tuple("#8YJ2Q", "Leader Example", 16),
                        tuple("#9CUV", "Co-Leader Example", 15),
                        tuple("#P2YLQ", "Elder Example", 12));
        assertThat(memberships())
                .extracting(r -> r.value1(), r -> r.value2(), r -> r.value3(), r -> r.value4())
                .containsExactly(
                        tuple("#8YJ2Q", "leader", utc(T1), null),
                        tuple("#9CUV", "co_leader", utc(T1), null),
                        tuple("#P2YLQ", "elder", utc(T1), null));
    }

    @Test
    void laterSnapshot_recordsLeavesJoinsAndRoleChanges() {
        processor.process(clanSnapshot(T1, clanWith(member("#8YJ2Q", "leader") + "," + member("#9CUV", "member"))));

        processor.process(clanSnapshot(T2, clanWith(member("#8YJ2Q", "leader") + "," + member("#P2YLQ", "member"))));
        processor.process(clanSnapshot(
                T2.plusSeconds(60), clanWith(member("#8YJ2Q", "coLeader") + "," + member("#P2YLQ", "member"))));

        assertThat(memberships())
                .extracting(r -> r.value1(), r -> r.value2(), r -> r.value3(), r -> r.value4())
                .containsExactly(
                        tuple("#8YJ2Q", "co_leader", utc(T1), null),
                        tuple("#9CUV", "member", utc(T1), utc(T2)),
                        tuple("#P2YLQ", "member", utc(T2), null));
    }

    @Test
    void sameSnapshotTwice_changesNothing() {
        var snapshot = clanSnapshot(T1, Fixtures.read("clan.json"));
        processor.process(snapshot);

        processor.process(snapshot);

        assertThat(memberships()).hasSize(3);
        assertThat(dsl.fetchCount(PLAYERS)).isEqualTo(3);
    }

    @Test
    void olderSnapshot_isIgnored() {
        processor.process(clanSnapshot(T2, clanWith(member("#8YJ2Q", "leader"))));

        processor.process(clanSnapshot(T1, clanWith(member("#9CUV", "leader"))));

        assertThat(memberships()).extracting(r -> r.value1()).containsExactly("#8YJ2Q");
    }

    @Test
    void playerMovingToAnotherClan_leavesThePreviousClan() {
        processor.process(clanSnapshot(T1, clanWith(member("#8YJ2Q", "member"))));

        processor.process(new ClanSnapshotStored(2, new Tag("#YYLQ2"), T2, """
                {"tag":"#YYLQ2","name":"Other Clan","memberList":[%s]}""".formatted(member("#8YJ2Q", "member"))));

        assertThat(dsl.select(CLANS.TAG, CLAN_MEMBERSHIPS.LEFT_AT)
                        .from(CLAN_MEMBERSHIPS)
                        .join(CLANS)
                        .on(CLANS.ID.eq(CLAN_MEMBERSHIPS.CLAN_ID))
                        .orderBy(CLAN_MEMBERSHIPS.JOINED_AT)
                        .fetch())
                .extracting(r -> r.value1(), r -> r.value2())
                .containsExactly(tuple("#2PQ0LY", utc(T2)), tuple("#YYLQ2", null));
    }

    @Test
    void unreadableSnapshot_isIgnored() {
        processor.process(clanSnapshot(T1, "{\"name\":\"no tag\"}"));

        assertThat(dsl.fetchCount(CLANS)).isZero();
    }

    @Test
    void playerSnapshot_updatesNameAndTownHallWhenNewer() {
        processor.process(clanSnapshot(T1, clanWith(member("#8YJ2Q", "leader"))));

        processor.process(new PlayerSnapshotStored(3, new Tag("#8YJ2Q"), T2, Fixtures.read("player.json")));

        var player = dsl.selectFrom(PLAYERS).fetchSingle();
        assertThat(player.getName()).isEqualTo("Leader Example");
        assertThat(player.getTownHallLevel()).isEqualTo(16);
        assertThat(player.getUpdatedAt()).isEqualTo(utc(T2));
    }

    @Test
    void olderPlayerSnapshot_doesNotOverwriteNewerData() {
        processor.process(clanSnapshot(T2, clanWith(member("#8YJ2Q", "leader"))));

        processor.process(new PlayerSnapshotStored(3, new Tag("#8YJ2Q"), T1, Fixtures.read("player.json")));

        assertThat(dsl.selectFrom(PLAYERS).fetchSingle().getName()).isEqualTo("Member #8YJ2Q");
    }

    @Test
    void playerSnapshot_ofAnUnknownPlayer_createsThePlayer() {
        processor.process(new PlayerSnapshotStored(3, new Tag("#8YJ2Q"), T1, Fixtures.read("player.json")));

        assertThat(dsl.selectFrom(PLAYERS).fetchSingle().getTag()).isEqualTo("#8YJ2Q");
    }
}
