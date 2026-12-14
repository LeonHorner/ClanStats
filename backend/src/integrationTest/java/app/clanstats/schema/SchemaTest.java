package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.CLAN_WARS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.IntegrationTestConfiguration;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Base class for schema tests: each test runs in a transaction that is rolled back, and helpers
 * insert the parent rows a test needs.
 */
@JooqTest
@Import(IntegrationTestConfiguration.class)
abstract class SchemaTest {

    static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 13, 12, 0, 0, 0, ZoneOffset.UTC);

    @Autowired
    DSLContext dsl;

    long clan(String tag) {
        return dsl.insertInto(CLANS)
                .set(CLANS.TAG, tag)
                .set(CLANS.NAME, "Example Clan")
                .set(CLANS.UPDATED_AT, T0)
                .returning(CLANS.ID)
                .fetchSingle()
                .getId();
    }

    long player(String tag) {
        return dsl.insertInto(PLAYERS)
                .set(PLAYERS.TAG, tag)
                .set(PLAYERS.NAME, "Example Player")
                .set(PLAYERS.TOWN_HALL_LEVEL, 12)
                .set(PLAYERS.UPDATED_AT, T0)
                .returning(PLAYERS.ID)
                .fetchSingle()
                .getId();
    }

    long clanGamesEvent(OffsetDateTime startsAt, OffsetDateTime endsAt) {
        return dsl.insertInto(CLAN_GAMES_EVENTS)
                .set(CLAN_GAMES_EVENTS.STARTS_AT, startsAt)
                .set(CLAN_GAMES_EVENTS.ENDS_AT, endsAt)
                .set(CLAN_GAMES_EVENTS.POINTS_CAP, 10_000)
                .returning(CLAN_GAMES_EVENTS.ID)
                .fetchSingle()
                .getId();
    }

    long war(long clanId) {
        return dsl.insertInto(CLAN_WARS)
                .set(CLAN_WARS.CLAN_ID, clanId)
                .set(CLAN_WARS.OPPONENT_TAG, "#2PQ0LY")
                .set(CLAN_WARS.OPPONENT_NAME, "Opponent Clan")
                .set(CLAN_WARS.STATE, "in_war")
                .set(CLAN_WARS.TEAM_SIZE, 15)
                .set(CLAN_WARS.ATTACKS_PER_MEMBER, 2)
                .set(CLAN_WARS.PREPARATION_START_TIME, T0)
                .set(CLAN_WARS.START_TIME, T0.plusDays(1))
                .set(CLAN_WARS.END_TIME, T0.plusDays(2))
                .set(CLAN_WARS.CLAN_STARS, 0)
                .set(CLAN_WARS.CLAN_DESTRUCTION, BigDecimal.ZERO)
                .set(CLAN_WARS.OPPONENT_STARS, 0)
                .set(CLAN_WARS.OPPONENT_DESTRUCTION, BigDecimal.ZERO)
                .set(CLAN_WARS.UPDATED_AT, T0)
                .returning(CLAN_WARS.ID)
                .fetchSingle()
                .getId();
    }

    static void assertAccepted(Runnable statement) {
        assertThatCode(statement::run).doesNotThrowAnyException();
    }

    static void assertRejectedBy(String constraint, Runnable statement) {
        assertThatThrownBy(statement::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
