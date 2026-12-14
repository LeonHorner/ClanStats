package app.clanstats.api.internal;

import static app.clanstats.api.internal.ApiTestData.CLAN;
import static app.clanstats.api.internal.ApiTestData.FORMER;
import static app.clanstats.api.internal.ApiTestData.LEADER;
import static app.clanstats.api.internal.ApiTestData.OTHER_CLAN;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import org.jooq.DSLContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "management.server.port=0")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ReadEndpointsIT {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private DSLContext dsl;

    @BeforeEach
    void seed() {
        new ApiTestData(dsl).seed();
    }

    @AfterEach
    void reset() {
        new ApiTestData(dsl).reset();
    }

    private String nextCursor(String uri, Object... variables) throws Exception {
        String body = mvc.get().uri(uri, variables).exchange().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonMapper.builder().build().readTree(body).path("nextCursor").asString();
    }

    @Nested
    class Clans {

        @Test
        void trackedClans_areListed() {
            assertThat(mvc.get().uri("/api/v1/clans"))
                    .hasStatusOk()
                    .hasHeader("Cache-Control", "max-age=60, public")
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"tag":"#2PQ0LY","name":"Example Clan",
                              "badgeUrl":"https://example.test/badges/200/example.png","memberCount":2}]
                            """);
        }

        @Test
        void clan_isFoundByTagAsUsersTypeIt() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}", "2pq0ly"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"tag":"#2PQ0LY","name":"Example Clan",
                             "badgeUrl":"https://example.test/badges/200/example.png","memberCount":2,"tracked":true,
                             "updatedAt":"2026-12-13T12:00:00Z"}
                            """);
        }

        @Test
        void untrackedClan_isMarkedAsNotTracked() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}", OTHER_CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.tracked")
                    .isEqualTo(false);
        }

        @Test
        void unknownClan_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}", "#QQQQ"))
                    .hasStatus(HttpStatus.NOT_FOUND)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "/api/v1/clans/{tag}",
                    "/api/v1/clans/{tag}/members",
                    "/api/v1/clans/{tag}/clan-games",
                    "/api/v1/clans/{tag}/wars",
                    "/api/v1/players/{tag}",
                    "/api/v1/players/{tag}/clan-games",
                    "/api/v1/players/{tag}/wars"
                })
        void invalidTag_isABadRequest(String uri) {
            assertThat(mvc.get().uri(uri, "not-a-tag"))
                    .hasStatus(HttpStatus.BAD_REQUEST)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void members_areTheCurrentMembersByRole() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/members", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"tag":"#8YJ2Q","name":"Leader Example","role":"leader","townHallLevel":16,
                              "joinedAt":"2026-10-01T00:00:00Z"},
                             {"tag":"#9CUV","name":"Co-Leader Example","role":"co_leader","townHallLevel":15,
                              "joinedAt":"2026-10-02T00:00:00Z"}]
                            """);
        }

        @Test
        void membersOfAnUnknownClan_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/members", "#QQQQ")).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class ClanGames {

        @Test
        void events_areListedNewestFirst() {
            assertThat(mvc.get().uri("/api/v1/clan-games"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"start":"2026-12-22T08:00:00Z","end":"2026-12-28T08:00:00Z","pointsCap":4000},
                             {"start":"2026-11-22T08:00:00Z","end":"2026-11-28T08:00:00Z","pointsCap":10000}]
                            """);
        }

        @Test
        void clanSeasons_arePagedNewestFirst() throws Exception {
            String cursor = nextCursor("/api/v1/clans/{tag}/clan-games?limit=1", CLAN);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games?limit=1", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"items":[{"start":"2026-12-22T08:00:00Z","end":"2026-12-28T08:00:00Z","pointsCap":4000,
                              "totalPoints":4000,"participants":1,"playersAtCap":1}]}
                            """);
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games?limit=1&cursor={cursor}", CLAN, cursor))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[{"start":"2026-11-22T08:00:00Z","end":"2026-11-28T08:00:00Z","pointsCap":10000,
                              "totalPoints":12500,"participants":2,"playersAtCap":1}],"nextCursor":null}
                            """);
        }

        @Test
        void clanResults_listThePlayersByPoints() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "2026-11-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"tag":"#8YJ2Q","name":"Leader Example","points":10000,"reachedCap":true},
                             {"tag":"#9CUV","name":"Co-Leader Example","points":2500,"reachedCap":false}]
                            """);
        }

        @Test
        void resultsOfAnUnknownEvent_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "2026-10-22T08:00:00Z"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void resultsWithAMalformedStart_areABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "yesterday"))
                    .hasStatus(HttpStatus.BAD_REQUEST)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void malformedCursor_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games?cursor=!!!", CLAN))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void playerSeasons_listTheResultsWithTheirClan() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}/clan-games", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[
                              {"start":"2026-12-22T08:00:00Z","end":"2026-12-28T08:00:00Z","pointsCap":4000,
                               "clanTag":"#2PQ0LY","clanName":"Example Clan","points":4000,"reachedCap":true},
                              {"start":"2026-11-22T08:00:00Z","end":"2026-11-28T08:00:00Z","pointsCap":10000,
                               "clanTag":"#2PQ0LY","clanName":"Example Clan","points":10000,"reachedCap":true}],
                             "nextCursor":null}
                            """);
        }
    }

    @Nested
    class Players {

        @Test
        void player_withTheirCurrentClan() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"tag":"#8YJ2Q","name":"Leader Example","townHallLevel":16,
                             "clan":{"tag":"#2PQ0LY","name":"Example Clan","role":"leader",
                                     "joinedAt":"2026-10-01T00:00:00Z"},
                             "updatedAt":"2026-12-13T12:00:00Z"}
                            """);
        }

        @Test
        void playerWhoChangedClans_showsTheCurrentClan() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}", FORMER))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.clan.tag")
                    .isEqualTo(OTHER_CLAN);
        }

        @Test
        void unknownPlayer_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}", "#QQQQ")).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class Wars {

        private static final String ENDED_WAR_JSON = """
                {"preparationStartTime":"2026-12-01T12:00:00Z","startTime":"2026-12-02T12:00:00Z",
                 "endTime":"2026-12-03T12:00:00Z","state":"ended","result":"win","teamSize":15,"attacksPerMember":2,
                 "clan":{"tag":"#2PQ0LY","name":"Example Clan","badgeUrl":"https://example.test/badges/200/example.png",
                         "stars":5,"destruction":83.5},
                 "opponent":{"tag":"#YYLQ2","name":"Other Clan","badgeUrl":null,"stars":4,"destruction":60.0}}
                """;

        @Test
        void clanWars_arePagedNewestFirst() throws Exception {
            String cursor = nextCursor("/api/v1/clans/{tag}/wars?limit=1", CLAN);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars?limit=1", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items[0].state")
                    .isEqualTo("in_war");
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars?limit=1&cursor={cursor}", CLAN, cursor))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("{\"items\":[" + ENDED_WAR_JSON + "],\"nextCursor\":null}");
        }

        @Test
        void war_containsTheParticipantsWithTheirAttacks() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars/{preparation}", CLAN, "2026-12-01T12:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("{\"war\":" + ENDED_WAR_JSON + ",\"participants\":[" + """
                                    {"side":"clan","tag":"#8YJ2Q","name":"Leader Example","townHallLevel":16,"mapPosition":1,
                                     "attacks":[{"order":1,"defenderTag":"#QQ0GG","stars":3,"destruction":100.0,
                                                 "durationSeconds":120}]},
                                    {"side":"clan","tag":"#9CUV","name":"Co-Leader Example","townHallLevel":15,
                                     "mapPosition":2,"attacks":[]},
                                    {"side":"opponent","tag":"#QQ0GG","name":"Opponent One","townHallLevel":15,
                                     "mapPosition":1,"attacks":[{"order":2,"defenderTag":"#9CUV","stars":2,
                                     "destruction":75.0,"durationSeconds":null}]}]}
                                    """);
        }

        @Test
        void unknownWar_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars/{preparation}", CLAN, "2026-11-01T12:00:00Z"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void playerWars_listTheirParticipationsWithAttacks() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}/wars", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[{"war":%s,"mapPosition":1,
                              "attacks":[{"order":1,"defenderTag":"#QQ0GG","stars":3,"destruction":100.0,
                                          "durationSeconds":120}]}],
                             "nextCursor":null}
                            """.formatted(ENDED_WAR_JSON));
        }
    }
}
