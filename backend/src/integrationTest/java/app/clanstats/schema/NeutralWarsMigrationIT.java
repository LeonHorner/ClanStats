package app.clanstats.schema;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** V15 moves wars stored per tracked clan to wars stored once for both clans. */
@Testcontainers
class NeutralWarsMigrationIT {

    @Container
    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine");

    private DriverManagerDataSource dataSource;
    private JdbcClient jdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        jdbc = JdbcClient.create(dataSource);
        migrateTo("14");
        jdbc.sql("""
                        insert into clans (tag, name, badge_url, updated_at) values
                            ('#8YJ2Q', 'Middle Clan', 'https://example.test/middle.png', '2026-12-01T00:00:00Z'),
                            ('#YYLQ2', 'Last Clan', null, '2026-12-01T00:00:00Z')
                        """).update();
    }

    private void migrateTo(String version) {
        Flyway.configure().dataSource(dataSource).target(version).load().migrate();
    }

    private void war(
            String clan, String opponent, String day, String state, @Nullable String result, int stars, int theirs) {
        jdbc.sql("""
                        insert into clan_wars (clan_id, opponent_tag, opponent_name, opponent_badge_url, state,
                            team_size, attacks_per_member, preparation_start_time, start_time, end_time, clan_stars,
                            clan_destruction, opponent_stars, opponent_destruction, result, updated_at)
                        select id, :opponent, 'Opponent', 'https://example.test/opponent.png', :state, 1, 2,
                            :day::timestamptz, :day::timestamptz + interval '1 day', :day::timestamptz + interval '2 days',
                            :stars, :stars * 10, :theirs, :theirs * 10, :result, :day::timestamptz + interval '3 days'
                        from clans where tag = :clan
                        """)
                .param("clan", clan)
                .param("opponent", opponent)
                .param("day", day)
                .param("state", state)
                .param("result", result)
                .param("stars", stars)
                .param("theirs", theirs)
                .update();
    }

    private List<@Nullable String> wars() {
        return jdbc.sql("""
                        select format('%s %s:%s %s:%s %s:%s %s %s', to_char(preparation_start_time at time zone 'UTC', 'MM-DD'),
                            clan_1_tag, clan_1_name, clan_2_tag, clan_2_name, clan_1_stars, clan_2_stars, state,
                            coalesce(winner, '-'))
                        from wars order by preparation_start_time
                        """).query(String.class).list();
    }

    @Test
    void wars_areOrderedByClanTagWithTheirWinner() {
        war("#8YJ2Q", "#2PQ0LY", "2026-12-01", "ended", "win", 3, 2);
        war("#8YJ2Q", "#9CUV", "2026-12-03", "ended", "win", 3, 2);
        war("#8YJ2Q", "#2PQ0LY", "2026-12-05", "ended", "lose", 1, 2);
        war("#8YJ2Q", "#9CUV", "2026-12-07", "ended", "tie", 2, 2);
        war("#8YJ2Q", "#9CUV", "2026-12-09", "ended", null, 1, 0);
        war("#8YJ2Q", "#9CUV", "2026-12-11", "in_war", null, 0, 1);

        migrateTo("15");

        assertThat(wars())
                .containsExactly(
                        "12-01 #2PQ0LY:Opponent #8YJ2Q:Middle Clan 2:3 ended clan_2",
                        "12-03 #8YJ2Q:Middle Clan #9CUV:Opponent 3:2 ended clan_1",
                        "12-05 #2PQ0LY:Opponent #8YJ2Q:Middle Clan 2:1 ended clan_1",
                        "12-07 #8YJ2Q:Middle Clan #9CUV:Opponent 2:2 ended tie",
                        "12-09 #8YJ2Q:Middle Clan #9CUV:Opponent 1:0 ended -",
                        "12-11 #8YJ2Q:Middle Clan #9CUV:Opponent 0:1 in_war -");
        assertThat(jdbc.sql("select clan_1_destruction || ' ' || clan_2_destruction from wars order by id limit 1")
                        .query(String.class)
                        .single())
                .isEqualTo("20.000 30.000");
        assertThat(jdbc.sql("select clan_2_badge_url from wars order by id limit 1")
                        .query(String.class)
                        .single())
                .isEqualTo("https://example.test/middle.png");
    }

    @Test
    void warStoredForBothClans_isKeptOnceWithTheObservedResult() {
        war("#YYLQ2", "#8YJ2Q", "2026-12-01", "ended", null, 1, 2);
        war("#8YJ2Q", "#YYLQ2", "2026-12-01", "ended", "win", 3, 1);

        migrateTo("15");

        assertThat(wars()).containsExactly("12-01 #8YJ2Q:Middle Clan #YYLQ2:Opponent 3:1 ended clan_1");
    }

    @Test
    void participantsAndAttacks_belongToTheirClan() {
        war("#8YJ2Q", "#2PQ0LY", "2026-12-01", "ended", "win", 3, 2);
        jdbc.sql("""
                        insert into clan_war_participants (war_id, side, player_tag, player_name, town_hall_level, map_position)
                        select id, side, tag, 'Player', 15, 1
                        from clan_wars, (values ('clan', '#P0Q'), ('opponent', '#L2U')) p (side, tag)
                        """).update();
        jdbc.sql("""
                        insert into clan_war_attacks (war_id, side, attack_order, attacker_tag, defender_tag, stars,
                            destruction_percentage, duration_seconds)
                        select id, side, n, attacker, defender, 2, 80, 100
                        from clan_wars, (values ('clan', 1, '#P0Q', '#L2U'), ('opponent', 2, '#L2U', '#P0Q'))
                            a (side, n, attacker, defender)
                        """).update();

        migrateTo("15");

        assertThat(jdbc.sql("select clan_tag || ' ' || player_tag from war_participants order by id")
                        .query(String.class)
                        .list())
                .containsExactly("#8YJ2Q #P0Q", "#2PQ0LY #L2U");
        assertThat(jdbc.sql("""
                        select clan_tag || ' ' || attacker_tag || ' ' || defender_tag || ' ' || duration_seconds
                        from war_attacks order by attack_order
                        """).query(String.class).list())
                .containsExactly("#8YJ2Q #P0Q #L2U 100", "#2PQ0LY #L2U #P0Q 100");
    }

    @Test
    void leagueWar_keepsItsSeasonAndRound() {
        war("#8YJ2Q", "#2PQ0LY", "2026-12-01", "ended", "win", 3, 2);
        jdbc.sql("""
                        insert into clan_war_league_groups (clan_id, season, state, updated_at)
                        select id, '2026-12', 'ended', now() from clans where tag = '#8YJ2Q'
                        """).update();
        jdbc.sql("""
                        update clan_wars set league_round = 4, war_tag = '#2Y0JQ8',
                            league_group_id = (select id from clan_war_league_groups)
                        """).update();

        migrateTo("15");

        assertThat(jdbc.sql("select league_season || ' ' || league_round || ' ' || war_tag from wars")
                        .query(String.class)
                        .single())
                .isEqualTo("2026-12 4 #2Y0JQ8");
    }

    @Test
    void newWars_getIdsAfterTheExistingOnes() {
        war("#8YJ2Q", "#2PQ0LY", "2026-12-01", "ended", "win", 3, 2);
        war("#8YJ2Q", "#2PQ0LY", "2026-12-03", "ended", "win", 3, 2);

        migrateTo("15");

        assertThat(jdbc.sql("""
                        insert into wars (clan_1_tag, clan_1_name, clan_1_stars, clan_1_destruction, clan_2_tag,
                            clan_2_name, clan_2_stars, clan_2_destruction, state, team_size, attacks_per_member,
                            preparation_start_time, start_time, end_time, updated_at)
                        values ('#2PQ0LY', 'A', 0, 0, '#9CUV', 'B', 0, 0, 'in_war', 1, 2, now(), now(), now(), now())
                        returning id
                        """).query(Long.class).single()).isEqualTo(3L);
    }
}
