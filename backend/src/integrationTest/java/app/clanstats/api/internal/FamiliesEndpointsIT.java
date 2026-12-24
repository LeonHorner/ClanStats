package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.MutableClock;
import java.time.Instant;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** A configured family of the example clan, the other clan and a clan that was never collected. */
@SpringBootTest(
        properties = {
            "clanstats.families[0].id=example-family",
            "clanstats.families[0].name=Example Family",
            "clanstats.families[0].clans=#2PQ0LY,yylq2,#QQ0GG"
        })
@AutoConfigureMockMvc
@Import(IntegrationTestConfiguration.class)
class FamiliesEndpointsIT {

    private static final String FAMILY_JSON = """
            {"id":"example-family","name":"Example Family","clans":[
              {"tag":"#2PQ0LY","name":"Example Clan","badgeUrl":"https://example.test/badges/200/example.png",
               "memberCount":2},
              {"tag":"#YYLQ2","name":"Other Clan","badgeUrl":null,"memberCount":1},
              {"tag":"#QQ0GG","name":null,"badgeUrl":null,"memberCount":null}]}
            """;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private DSLContext dsl;

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void seed() {
        clock.set(Instant.parse("2026-12-24T12:00:00Z"));
        var data = new ApiTestData(dsl);
        data.seed();
        data.leagueSeason();
    }

    @Test
    void families_areListedWithTheirClans() {
        assertThat(mvc.get().uri("/api/v1/families"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("[" + FAMILY_JSON + "]");
    }

    @Test
    void family_isFoundById() {
        assertThat(mvc.get().uri("/api/v1/families/{id}", "example-family"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo(FAMILY_JSON);
    }

    @Test
    void unknownFamily_isNotFound() {
        assertThat(mvc.get().uri("/api/v1/families/{id}", "other-family")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/v1/families/{id}/history", "other-family"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void history_sumsTheClanGamesOfTheClansPerEvent() {
        var history = assertThat(mvc.get().uri("/api/v1/families/{id}/history", "example-family"))
                .hasStatusOk()
                .bodyJson();

        history.extractingPath("$.clanGames[*].eventStart")
                .asArray()
                .containsExactly("2026-12-22T08:00:00Z", "2026-11-22T08:00:00Z");
        history.extractingPath("$.clanGames[1].totalPoints").isEqualTo(12_500);
    }

    /** Both clans of the seeded wars belong to the family, so each war is a win and a loss for it. */
    @Test
    void history_countsTheEndedWarsOfEachClanPerMonth() {
        var history = assertThat(mvc.get().uri("/api/v1/families/{id}/history", "example-family"))
                .hasStatusOk()
                .bodyJson();

        history.extractingPath("$.wars").asArray().hasSize(12);
        history.extractingPath("$.wars[0]")
                .isEqualTo(java.util.Map.of("month", "2026-12", "wars", 2, "wins", 1, "losses", 1, "ties", 0));
        history.extractingPath("$.wars[1]")
                .isEqualTo(java.util.Map.of("month", "2026-11", "wars", 2, "wins", 1, "losses", 1, "ties", 0));
    }

    @Test
    void history_countsTheMembersOfTheClansWhoseMembersAreKnown() {
        var history = assertThat(mvc.get().uri("/api/v1/families/{id}/history", "example-family"))
                .hasStatusOk()
                .bodyJson();

        history.extractingPath("$.members").asArray().hasSize(12);
        history.extractingPath("$.members[0]")
                .isEqualTo(java.util.Map.of(
                        "month",
                        "2026-12",
                        "members",
                        3,
                        "clans",
                        java.util.List.of(
                                java.util.Map.of("tag", "#2PQ0LY", "members", 3),
                                nullMembers("#YYLQ2"),
                                nullMembers("#QQ0GG"))));
        history.extractingPath("$.members[4].members").isEqualTo(0);
    }

    private static java.util.Map<String, Object> nullMembers(String tag) {
        var clan = new java.util.HashMap<String, Object>();
        clan.put("tag", tag);
        clan.put("members", null);
        return clan;
    }
}
