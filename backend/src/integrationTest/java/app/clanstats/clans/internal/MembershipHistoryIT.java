package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_MEMBERSHIPS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.clans.MembershipHistory;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(IntegrationTestConfiguration.class)
class MembershipHistoryIT {

    private static final Tag CLAN = new Tag("#2PQ0LY");
    private static final Tag MEMBER = new Tag("#8YJ2Q");
    private static final Tag OTHER = new Tag("#9CUV");
    private static final Instant T0 = Instant.parse("2027-01-22T08:00:00Z");

    @Autowired
    private MembershipHistory history;

    @Autowired
    private DSLContext dsl;

    private long clanId;

    @BeforeEach
    void clan() {
        clanId = dsl.insertInto(CLANS)
                .set(CLANS.TAG, CLAN.value())
                .set(CLANS.NAME, "Example Clan")
                .set(CLANS.UPDATED_AT, utc(T0))
                .returning(CLANS.ID)
                .fetchSingle()
                .getId();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private void membership(Tag player, Instant joinedAt, @Nullable Instant leftAt) {
        long playerId = dsl.insertInto(PLAYERS)
                .set(PLAYERS.TAG, player.value())
                .set(PLAYERS.NAME, "Example")
                .set(PLAYERS.TOWN_HALL_LEVEL, 15)
                .set(PLAYERS.UPDATED_AT, utc(T0))
                .onConflict(PLAYERS.TAG)
                .doUpdate()
                .set(PLAYERS.NAME, "Example")
                .returning(PLAYERS.ID)
                .fetchSingle()
                .getId();
        dsl.insertInto(CLAN_MEMBERSHIPS)
                .set(CLAN_MEMBERSHIPS.CLAN_ID, clanId)
                .set(CLAN_MEMBERSHIPS.PLAYER_ID, playerId)
                .set(CLAN_MEMBERSHIPS.ROLE, "member")
                .set(CLAN_MEMBERSHIPS.JOINED_AT, utc(joinedAt))
                .set(CLAN_MEMBERSHIPS.LEFT_AT, leftAt == null ? null : utc(leftAt))
                .execute();
    }

    @Test
    void membersAt_includesMembersWhoJoinedAtOrBeforeTheTime() {
        membership(MEMBER, T0.minusSeconds(3600), null);
        membership(OTHER, T0, null);

        assertThat(history.membersAt(CLAN, T0))
                .hasValueSatisfying(members -> assertThat(members).containsExactlyInAnyOrder(MEMBER, OTHER));
    }

    @Test
    void membersAt_excludesMembersWhoJoinedLater() {
        membership(MEMBER, T0.minusSeconds(3600), null);
        membership(OTHER, T0.plusSeconds(1), null);

        assertThat(history.membersAt(CLAN, T0))
                .hasValueSatisfying(members -> assertThat(members).containsExactly(MEMBER));
    }

    @Test
    void membersAt_excludesMembersWhoHadLeft() {
        membership(MEMBER, T0.minusSeconds(7200), T0);
        membership(OTHER, T0.minusSeconds(7200), T0.plusSeconds(1));

        assertThat(history.membersAt(CLAN, T0))
                .hasValueSatisfying(members -> assertThat(members).containsExactly(OTHER));
    }

    @Test
    void membersAt_beforeTheClanWasFirstObserved_isUnknown() {
        membership(MEMBER, T0.plusSeconds(60), null);

        assertThat(history.membersAt(CLAN, T0)).isEmpty();
    }

    @Test
    void membersAt_ofAnUnknownClan_isUnknown() {
        assertThat(history.membersAt(new Tag("#P2YLQ"), T0)).isEmpty();
    }

    @Test
    void joinedBetween_listsTheFirstJoinOfEachPlayerInThePeriod() {
        membership(MEMBER, T0.plusSeconds(3600), T0.plusSeconds(7200));
        membership(MEMBER, T0.plusSeconds(10_800), null);
        membership(OTHER, T0.plusSeconds(86_400), null);

        assertThat(history.joinedBetween(CLAN, T0, T0.plusSeconds(86_400)))
                .containsExactlyInAnyOrderEntriesOf(
                        java.util.Map.of(MEMBER, T0.plusSeconds(3600), OTHER, T0.plusSeconds(86_400)));
    }

    @Test
    void joinedBetween_excludesJoinsAtTheStartOrAfterTheEnd() {
        membership(MEMBER, T0, null);
        membership(OTHER, T0.plusSeconds(86_401), null);

        assertThat(history.joinedBetween(CLAN, T0, T0.plusSeconds(86_400))).isEmpty();
    }

    @Test
    void joinedBetween_ofAnUnknownClan_isEmpty() {
        membership(MEMBER, T0.plusSeconds(60), null);

        assertThat(history.joinedBetween(new Tag("#P2YLQ"), T0, T0.plusSeconds(86_400)))
                .isEmpty();
    }
}
