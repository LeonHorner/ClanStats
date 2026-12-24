package app.clanstats.api.internal;

import static app.clanstats.api.internal.ApiTestData.CLAN;
import static app.clanstats.api.internal.ApiTestData.CO_LEADER;
import static app.clanstats.api.internal.ApiTestData.DECEMBER_GAMES;
import static app.clanstats.api.internal.ApiTestData.FORMER;
import static app.clanstats.api.internal.ApiTestData.LEADER;
import static app.clanstats.api.internal.ApiTestData.NOVEMBER_GAMES;
import static app.clanstats.api.internal.ApiTestData.OTHER_CLAN;
import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import app.clanstats.MutableClock;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.jooq.DSLContext;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(IntegrationTestConfiguration.class)
class ReadEndpointsIT {

    private static final String FORMER_CLAN = "#9LQ8P";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private DSLContext dsl;

    private ApiTestData data;

    @Autowired
    private MutableClock clock;

    /** During the December Clan Games, after the November ones. */
    @BeforeEach
    void seed() {
        clock.set(Instant.parse("2026-12-24T12:00:00Z"));
        data = new ApiTestData(dsl);
        data.seed();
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
                              "badgeUrl":"https://example.test/badges/200/example.png","memberCount":2,"tracked":true}]
                            """);
        }

        @Test
        void formerlyTrackedClans_areNotListedByDefault() {
            data.formerClan(FORMER_CLAN, "A Former Clan");

            assertThat(mvc.get().uri("/api/v1/clans"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$[*].tag")
                    .isEqualTo(List.of(CLAN));
        }

        /** The other clan is known only as an opponent, so it is not a formerly tracked clan. */
        @Test
        void formerlyTrackedClans_areListedOnRequest() {
            data.formerClan(FORMER_CLAN, "A Former Clan");

            assertThat(mvc.get().uri("/api/v1/clans?includeFormer=true"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"tag":"#9LQ8P","name":"A Former Clan","badgeUrl":null,"memberCount":0,"tracked":false},
                             {"tag":"#2PQ0LY","name":"Example Clan",
                              "badgeUrl":"https://example.test/badges/200/example.png","memberCount":2,"tracked":true}]
                            """);
        }

        @Test
        void formerlyTrackedClan_withoutData_isNotListed() {
            data.formerlyTracked(FORMER_CLAN);

            assertThat(mvc.get().uri("/api/v1/clans?includeFormer=true"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$[*].tag")
                    .isEqualTo(List.of(CLAN));
        }

        @Test
        void clan_isFoundByTagAsUsersTypeIt() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}", "2pq0ly"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"tag":"#2PQ0LY","name":"Example Clan",
                             "badgeUrl":"https://example.test/badges/200/example.png","memberCount":2,"tracked":true,
                             "formerlyTracked":false,"updatedAt":"2026-12-13T12:00:00Z"}
                            """);
        }

        @Test
        void neverTrackedClan_isMarkedAsNeitherTrackedNorFormerlyTracked() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}", OTHER_CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"tracked":false,"formerlyTracked":false}
                            """);
        }

        @Test
        void formerlyTrackedClan_isMarkedAsFormerlyTracked() {
            data.formerClan(FORMER_CLAN, "A Former Clan");

            assertThat(mvc.get().uri("/api/v1/clans/{tag}", FORMER_CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"tracked":false,"formerlyTracked":true}
                            """);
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
                            [{"tag":"#8YJ2Q","name":"Leader Example","points":10000,"reachedCap":true,
                              "pointsInAllEvents":14000,"target":null,"targetStatus":null,"lateJoin":null},
                             {"tag":"#9CUV","name":"Co-Leader Example","points":2500,"reachedCap":false,
                              "pointsInAllEvents":2500,"target":null,"targetStatus":null,"lateJoin":null}]
                            """);
        }

        @Test
        void clanResults_judgeEachPlayerByTheTargetOfTheirTownHallLevel() {
            data.target(null, NOVEMBER_GAMES, 3_000, 16, 4_000);
            data.baselineTownHall(LEADER, 16);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "2026-11-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"tag":"#8YJ2Q","name":"Leader Example","points":10000,"reachedCap":true,
                              "pointsInAllEvents":14000,"target":4000,"targetStatus":"reached","lateJoin":null},
                             {"tag":"#9CUV","name":"Co-Leader Example","points":2500,"reachedCap":false,
                              "pointsInAllEvents":2500,"target":3000,"targetStatus":"missed","lateJoin":null}]
                            """);
        }

        @Test
        void clanResults_whileTheEventRuns_markPlayersBelowTheTargetAsInProgress_evenAfterJoiningLate() {
            data.target(CLAN, DECEMBER_GAMES, 1_000, 16, 4_000);
            data.lateMember("#UV02", DECEMBER_GAMES, 500);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "2026-12-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            [{"tag":"#8YJ2Q","target":1000,"targetStatus":"reached","lateJoin":null},
                             {"tag":"#UV02","target":1000,"targetStatus":"in_progress",
                              "lateJoin":{"joinedAt":"2026-12-23T08:00:00Z","day":2,"remainingSeconds":432000}},
                             {"tag":"#P2YLQ","target":1000,"targetStatus":"in_progress","lateJoin":null}]
                            """);
        }

        @Test
        void clanResults_afterTheEvent_markALateJoinerBelowTheTargetAsMissed_withTheirJoin() {
            data.target(CLAN, NOVEMBER_GAMES, 3_000, 16, 4_000);
            data.lateMember("#UV02", NOVEMBER_GAMES, 500);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}", CLAN, "2026-11-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$[?(@.tag == '#UV02')]")
                    .isEqualTo(List.of(java.util.Map.of(
                            "tag",
                            "#UV02",
                            "name",
                            "Late Member",
                            "points",
                            500,
                            "reachedCap",
                            false,
                            "pointsInAllEvents",
                            500,
                            "target",
                            3000,
                            "targetStatus",
                            "missed",
                            "lateJoin",
                            java.util.Map.of(
                                    "joinedAt", "2026-11-23T08:00:00Z", "day", 2, "remainingSeconds", 432000))));
        }

        @Test
        void playerSeasons_includeTheLateJoin() {
            data.lateMember("#UV02", DECEMBER_GAMES, 500);

            assertThat(mvc.get().uri("/api/v1/players/{tag}/clan-games", "#UV02"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items[0].lateJoin.day")
                    .isEqualTo(2);
        }

        @Test
        void clanDays_splitThePointsOfEachPlayerAndTheClanIntoEventDays() {
            data.observation(LEADER, NOVEMBER_GAMES, 2, 6_000);
            data.observation(LEADER, NOVEMBER_GAMES, 30, 10_000);
            data.observation(CO_LEADER, NOVEMBER_GAMES, 20, 2_500);

            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}/days", CLAN, "2026-11-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"days":[
                              {"day":1,"start":"2026-11-22T08:00:00Z","end":"2026-11-23T08:00:00Z","points":8500},
                              {"day":2,"start":"2026-11-23T08:00:00Z","end":"2026-11-24T08:00:00Z","points":4000},
                              {"day":3,"start":"2026-11-24T08:00:00Z","end":"2026-11-25T08:00:00Z","points":0},
                              {"day":4,"start":"2026-11-25T08:00:00Z","end":"2026-11-26T08:00:00Z","points":0},
                              {"day":5,"start":"2026-11-26T08:00:00Z","end":"2026-11-27T08:00:00Z","points":0},
                              {"day":6,"start":"2026-11-27T08:00:00Z","end":"2026-11-28T08:00:00Z","points":0}],
                             "players":[
                              {"tag":"#8YJ2Q","name":"Leader Example","pointsPerDay":[6000,4000,0,0,0,0]},
                              {"tag":"#9CUV","name":"Co-Leader Example","pointsPerDay":[2500,0,0,0,0,0]}]}
                            """);
        }

        @Test
        void clanDaysOfAnEventOfWhichOnlyTheTotalsAreKnown_areEmpty() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}/days", CLAN, "2026-11-22T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("{\"days\":[],\"players\":[]}");
        }

        @Test
        void daysOfAnUnknownEvent_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}/days", CLAN, "2026-10-22T08:00:00Z"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void daysOfAnUnknownClan_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/clan-games/{start}/days", "#QQQQ", "2026-11-22T08:00:00Z"))
                    .hasStatus(HttpStatus.NOT_FOUND);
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
            data.observation(LEADER, NOVEMBER_GAMES, 2, 4_000);
            data.observation(LEADER, NOVEMBER_GAMES, 30, 10_000);

            assertThat(mvc.get().uri("/api/v1/players/{tag}/clan-games", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[
                              {"start":"2026-12-22T08:00:00Z","end":"2026-12-28T08:00:00Z","pointsCap":4000,
                               "clanTag":"#2PQ0LY","clanName":"Example Clan","points":4000,"reachedCap":true,
                               "target":null,"targetStatus":null,"lateJoin":null,"pointsPerDay":[]},
                              {"start":"2026-11-22T08:00:00Z","end":"2026-11-28T08:00:00Z","pointsCap":10000,
                               "clanTag":"#2PQ0LY","clanName":"Example Clan","points":10000,"reachedCap":true,
                               "target":null,"targetStatus":null,"lateJoin":null,"pointsPerDay":[4000,6000,0,0,0,0]}],
                             "nextCursor":null}
                            """);
        }

        @Test
        void playerSeasons_judgeEachSeasonByTheTargetThatAppliedThen() {
            data.target(null, NOVEMBER_GAMES, 3_000, 16, 10_000);
            data.target(null, DECEMBER_GAMES, 2_000, 16, 4_000);
            data.baselineTownHall(LEADER, 16);

            assertThat(mvc.get().uri("/api/v1/players/{tag}/clan-games", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"items":[{"start":"2026-12-22T08:00:00Z","target":4000,"targetStatus":"reached"},
                                      {"start":"2026-11-22T08:00:00Z","target":10000,"targetStatus":"reached"}]}
                            """);
        }
    }

    @Nested
    class Donations {

        @BeforeEach
        void donations() {
            data.donation(CLAN, FORMER, Instant.parse("2026-11-25T10:00:00Z"), 50, 0);
            data.donation(CLAN, LEADER, Instant.parse("2026-12-02T10:00:00Z"), 300, 0);
            data.donation(CLAN, LEADER, Instant.parse("2026-12-02T18:00:00Z"), 200, 50);
            data.donation(CLAN, LEADER, Instant.parse("2026-12-03T09:00:00Z"), 100, 0);
            data.donation(CLAN, CO_LEADER, Instant.parse("2026-12-05T12:00:00Z"), 0, 400);
        }

        @Test
        void clanDonations_coverTheCurrentMonthByDefault() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"from":"2026-12-01T00:00:00Z","to":"2026-12-24T12:00:00Z","members":[
                              {"tag":"#8YJ2Q","name":"Leader Example","donated":600,"received":50},
                              {"tag":"#9CUV","name":"Co-Leader Example","donated":0,"received":400}]}
                            """);
        }

        @Test
        void clanDonations_ofAPeriod_includeFormerMembersAndMembersWithoutDonations() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/clans/{tag}/donations?from={from}&to={to}",
                                    CLAN,
                                    "2026-11-24T08:00:00Z",
                                    "2026-12-01T08:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"from":"2026-11-24T08:00:00Z","to":"2026-12-01T08:00:00Z","members":[
                              {"tag":"#P2YLQ","name":"Former Member","donated":50,"received":0},
                              {"tag":"#9CUV","name":"Co-Leader Example","donated":0,"received":0},
                              {"tag":"#8YJ2Q","name":"Leader Example","donated":0,"received":0}]}
                            """);
        }

        @Test
        void clanDonations_withAnEmptyPeriod_areABadRequest() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/clans/{tag}/donations?from={from}&to={to}",
                                    CLAN,
                                    "2026-12-01T08:00:00Z",
                                    "2026-12-01T08:00:00Z"))
                    .hasStatus(HttpStatus.BAD_REQUEST)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void donationsOfAnUnknownClan_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations", "#QQQQ")).hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void seasons_areTheCalendarMonthsWithDonationsNewestFirst() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/seasons", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"start":"2026-12-01T00:00:00Z","end":null},
                             {"start":"2026-11-01T00:00:00Z","end":"2026-12-01T00:00:00Z"}]
                            """);
        }

        @Test
        void seasons_includeTheCurrentMonthWithoutDonations() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/seasons", OTHER_CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            [{"start":"2026-12-01T00:00:00Z","end":null}]
                            """);
        }

        @Test
        void playerHistory_perHour_listsEveryHourOfThePeriod() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/players/{tag}/donations/history?interval=hour&from={from}&to={to}",
                                    LEADER,
                                    "2026-12-02T09:00:00Z",
                                    "2026-12-02T12:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"from":"2026-12-02T09:00:00Z","to":"2026-12-02T12:00:00Z","interval":"hour","buckets":[
                              {"start":"2026-12-02T09:00:00Z","donated":0,"received":0},
                              {"start":"2026-12-02T10:00:00Z","donated":300,"received":0},
                              {"start":"2026-12-02T11:00:00Z","donated":0,"received":0}]}
                            """);
        }

        @Test
        void clanHistory_perWeek_sumsAllPlayersOfTheClan() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/clans/{tag}/donations/history?interval=week&from={from}&to={to}",
                                    CLAN,
                                    "2026-11-23T00:00:00Z",
                                    "2026-12-07T00:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"from":"2026-11-23T00:00:00Z","to":"2026-12-07T00:00:00Z","interval":"week","buckets":[
                              {"start":"2026-11-23T00:00:00Z","donated":50,"received":0},
                              {"start":"2026-11-30T00:00:00Z","donated":600,"received":450}]}
                            """);
        }

        @Test
        void clanHistory_byDefault_coversTheLast30DaysPerDay() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/history", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"from":"2026-11-25T00:00:00Z","to":"2026-12-24T12:00:00Z","interval":"day"}
                            """);
        }

        @Test
        void clanHistory_perMonth_coversTheLast12MonthsByDefault() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/history?interval=month", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isLenientlyEqualTo("""
                            {"from":"2026-01-01T00:00:00Z","interval":"month"}
                            """);
        }

        @Test
        void history_withAnUnknownInterval_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/history?interval=quarter", CLAN))
                    .hasStatus(HttpStatus.BAD_REQUEST)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void history_withTooManyBuckets_isABadRequest() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/players/{tag}/donations/history?interval=hour&from={from}&to={to}",
                                    LEADER,
                                    "2025-01-01T00:00:00Z",
                                    "2026-12-01T00:00:00Z"))
                    .hasStatus(HttpStatus.BAD_REQUEST)
                    .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        void historyOfAnUnknownClan_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/donations/history", "#QQQQ"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void playerDonations_arePerDayOfTheLast30DaysByDefault() {
            assertThat(mvc.get().uri("/api/v1/players/{tag}/donations", LEADER))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"from":"2026-11-24T12:00:00Z","to":"2026-12-24T12:00:00Z","days":[
                              {"date":"2026-12-02","donated":500,"received":50},
                              {"date":"2026-12-03","donated":100,"received":0}]}
                            """);
        }

        @Test
        void playerDonations_ofAPeriod_onlyIncludeItsDays() {
            assertThat(mvc.get()
                            .uri(
                                    "/api/v1/players/{tag}/donations?from={from}&to={to}",
                                    LEADER,
                                    "2026-12-03T00:00:00Z",
                                    "2026-12-04T00:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.days[*].date")
                    .isEqualTo(List.of("2026-12-03"));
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

        @Test
        void search_findsPlayersByPartOfTheirNameWithTheirCurrentClan() {
            assertThat(mvc.get().uri("/api/v1/players?query={query}", "LEADER"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[
                              {"tag":"#9CUV","name":"Co-Leader Example","clan":{"tag":"#2PQ0LY","name":"Example Clan"}},
                              {"tag":"#8YJ2Q","name":"Leader Example","clan":{"tag":"#2PQ0LY","name":"Example Clan"}}],
                             "nextCursor":null}
                            """);
        }

        @Test
        void search_findsAFormerMemberWhoIsInNoClan() {
            data.leaveAllClans(FORMER);

            assertThat(mvc.get().uri("/api/v1/players?query={query}", "former"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[{"tag":"#P2YLQ","name":"Former Member","clan":null}],"nextCursor":null}
                            """);
        }

        @Test
        void search_findsAPlayerByPartOfTheTag() {
            assertThat(mvc.get().uri("/api/v1/players?query={query}", "#8yj"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items[*].tag")
                    .asArray()
                    .containsExactly(LEADER);
        }

        @Test
        void search_isPagedByNameAndTag() throws Exception {
            String cursor = nextCursor("/api/v1/players?query=example&limit=1");

            assertThat(mvc.get().uri("/api/v1/players?query=example&limit=1&cursor={cursor}", cursor))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"items":[
                              {"tag":"#8YJ2Q","name":"Leader Example","clan":{"tag":"#2PQ0LY","name":"Example Clan"}}],
                             "nextCursor":null}
                            """);
        }

        @Test
        void search_takesWildcardsLiterally() {
            assertThat(mvc.get().uri("/api/v1/players?query={query}", "%%"))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items")
                    .asArray()
                    .isEmpty();
        }

        @Test
        void search_withOneCharacter_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/players?query=a")).hasStatus(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    class Wars {

        private static final String ENDED_WAR_JSON = """
                {"preparationStartTime":"2026-12-01T12:00:00Z","startTime":"2026-12-02T12:00:00Z",
                 "endTime":"2026-12-03T12:00:00Z","state":"ended","result":"win","teamSize":15,"attacksPerMember":2,
                 "clan":{"tag":"#2PQ0LY","name":"Example Clan","badgeUrl":"https://example.test/badges/200/example.png",
                         "stars":5,"destruction":83.5},
                 "opponent":{"tag":"#YYLQ2","name":"Other Clan","badgeUrl":null,"stars":4,"destruction":60.0},
                 "league":null}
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

    @Nested
    class WarLeague {

        private static final String LEAGUE_WAR_JSON = """
                {"preparationStartTime":"2026-11-03T08:00:00Z","startTime":"2026-11-04T08:00:00Z",
                 "endTime":"2026-11-05T08:00:00Z","state":"ended","result":"win","teamSize":15,"attacksPerMember":1,
                 "clan":{"tag":"#2PQ0LY","name":"Example Clan","badgeUrl":"https://example.test/badges/200/example.png",
                         "stars":3,"destruction":50.5},
                 "opponent":{"tag":"#YYLQ2","name":"Other Clan","badgeUrl":null,"stars":2,"destruction":40.0},
                 "league":{"season":"2026-11","round":1}}
                """;

        private static final String SEASON_JSON = """
                {"season":"2026-11","state":"ended","wars":1,"wins":1,"losses":0,"ties":0,"stars":3,"attacks":1,
                 "missedAttacks":1}
                """;

        @BeforeEach
        void leagueSeason() {
            data.leagueSeason();
        }

        @Test
        void seasons_listTheResultsAndAttacksPerSeason() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/war-league", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("[" + SEASON_JSON + "]");
        }

        @Test
        void season_listsTheWarsAndEachMembersAttacks() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/war-league/{season}", CLAN, "2026-11"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"season":%s,"wars":[%s],"members":[
                              {"tag":"#8YJ2Q","name":"Leader Example","wars":1,"attacks":1,"missedAttacks":0,"stars":3,
                               "destruction":100.0},
                              {"tag":"#9CUV","name":"Co-Leader Example","wars":1,"attacks":0,"missedAttacks":1,
                               "stars":0,"destruction":0.0}]}
                            """.formatted(SEASON_JSON, LEAGUE_WAR_JSON));
        }

        @Test
        void leagueWars_canBeListedSeparately() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars?type=league", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("{\"items\":[" + LEAGUE_WAR_JSON + "],\"nextCursor\":null}");
        }

        @Test
        void regularWars_excludeLeagueWars() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars?type=regular", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items[*].league")
                    .asArray()
                    .hasSize(2)
                    .containsOnlyNulls();
        }

        @Test
        void allWars_includeLeagueWars() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .extractingPath("$.items")
                    .asArray()
                    .hasSize(3);
        }

        @Test
        void unknownWarType_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/wars?type=friendly", CLAN))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void unknownSeason_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/war-league/{season}", CLAN, "2026-10"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void malformedSeason_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/war-league/{season}", CLAN, "2026-13"))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void seasonsOfAnUnknownClan_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/war-league", "#QQQQ")).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class RaidWeekends {

        private static final String WEEKEND_JSON = """
                {"startTime":"2026-12-18T07:00:00Z","endTime":"2026-12-21T07:00:00Z","state":"ended",
                 "capitalTotalLoot":20000,"raidsCompleted":1,"totalAttacks":5,"enemyDistrictsDestroyed":6,
                 "offensiveReward":500,"defensiveReward":200,"attackers":1,"unusedAttacks":11}
                """;

        @BeforeEach
        void raidWeekend() {
            data.raidWeekend();
        }

        @Test
        void weekends_arePagedNewestFirst() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/raid-weekends", CLAN))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("{\"items\":[" + WEEKEND_JSON + "],\"nextCursor\":null}");
        }

        @Test
        void weekend_listsEveryMemberOfTheClanWithUnusedAttacks() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/raid-weekends/{start}", CLAN, "2026-12-18T07:00:00Z"))
                    .hasStatusOk()
                    .bodyJson()
                    .isStrictlyEqualTo("""
                            {"weekend":%s,"members":[
                              {"tag":"#8YJ2Q","name":"Leader Example","attacks":5,"attackLimit":6,"unusedAttacks":1,
                               "capitalLoot":20000},
                              {"tag":"#9CUV","name":"Co-Leader Example","attacks":0,"attackLimit":5,"unusedAttacks":5,
                               "capitalLoot":0},
                              {"tag":"#P2YLQ","name":"Former Member","attacks":0,"attackLimit":5,"unusedAttacks":5,
                               "capitalLoot":0}]}
                            """.formatted(WEEKEND_JSON));
        }

        @Test
        void unknownWeekend_isNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/raid-weekends/{start}", CLAN, "2026-12-11T07:00:00Z"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void malformedStart_isABadRequest() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/raid-weekends/{start}", CLAN, "friday"))
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void weekendsOfAnUnknownClan_areNotFound() {
            assertThat(mvc.get().uri("/api/v1/clans/{tag}/raid-weekends", "#QQQQ"))
                    .hasStatus(HttpStatus.NOT_FOUND);
        }
    }
}
