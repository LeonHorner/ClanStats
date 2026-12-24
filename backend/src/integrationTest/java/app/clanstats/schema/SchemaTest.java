package app.clanstats.schema;

import static app.clanstats.jooq.Tables.CLANS;
import static app.clanstats.jooq.Tables.CLAN_GAMES_EVENTS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static app.clanstats.jooq.Tables.WARS;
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

    long war() {
        return war("#2PQ0LY", "#8YJ2Q");
    }

    long war(String clan1, String clan2) {
        return dsl.insertInto(WARS)
                .set(WARS.CLAN_1_TAG, clan1)
                .set(WARS.CLAN_1_NAME, "Example Clan")
                .set(WARS.CLAN_2_TAG, clan2)
                .set(WARS.CLAN_2_NAME, "Opponent Clan")
                .set(WARS.STATE, "in_war")
                .set(WARS.TEAM_SIZE, 15)
                .set(WARS.ATTACKS_PER_MEMBER, 2)
                .set(WARS.PREPARATION_START_TIME, T0)
                .set(WARS.START_TIME, T0.plusDays(1))
                .set(WARS.END_TIME, T0.plusDays(2))
                .set(WARS.CLAN_1_STARS, 0)
                .set(WARS.CLAN_1_DESTRUCTION, BigDecimal.ZERO)
                .set(WARS.CLAN_2_STARS, 0)
                .set(WARS.CLAN_2_DESTRUCTION, BigDecimal.ZERO)
                .set(WARS.UPDATED_AT, T0)
                .returning(WARS.ID)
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
