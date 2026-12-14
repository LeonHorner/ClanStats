package app.clanstats.collector.jobs;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.WarState;
import app.clanstats.collector.TimeWindow;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SchedulingPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    private static SchedulingPolicy policyWith(TimeWindow... windows) {
        List<TimeWindow> all = List.of(windows);
        return new SchedulingPolicy(
                TestProperties.defaults(),
                (from, to) -> all.stream()
                        .filter(w -> w.start().isBefore(to) && w.end().isAfter(from))
                        .toList());
    }

    private static Instant minutes(long minutes) {
        return NOW.plus(Duration.ofMinutes(minutes));
    }

    @Nested
    class Players {

        @Test
        void outsideIntensivePeriods_usesTheNormalInterval() {
            assertThat(policyWith().nextPlayerFetch(NOW, null)).isEqualTo(NOW.plus(Duration.ofHours(6)));
        }

        @Test
        void duringAnIntensivePeriod_usesTheIntensiveInterval() {
            var policy = policyWith(new TimeWindow(minutes(-60), minutes(60 * 24)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(15));
        }

        @Test
        void beforeAnIntensivePeriod_fetchesTheMarginBeforeItsStart() {
            var policy = policyWith(new TimeWindow(minutes(120), minutes(120 + 60 * 24 * 6)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(115));
        }

        @Test
        void withinTheMarginBeforeAPeriod_fetchesAtItsStart() {
            var policy = policyWith(new TimeWindow(minutes(3), minutes(3 + 60 * 24)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(3));
        }

        @Test
        void exactlyTheMarginBeforeAPeriod_fetchesAtItsStart() {
            var policy = policyWith(new TimeWindow(minutes(5), minutes(5 + 60 * 24)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(5));
        }

        @Test
        void shortlyBeforeAPeriodEnds_fetchesTheMarginAfterItsEnd() {
            var policy = policyWith(new TimeWindow(minutes(-60 * 24), minutes(5)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(10));
        }

        @Test
        void justAfterAPeriodEnded_fetchesTheMarginAfterItsEnd() {
            var policy = policyWith(new TimeWindow(minutes(-60 * 24), minutes(-2)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(minutes(3));
        }

        @Test
        void aPeriodBeyondTheNextFetch_doesNotChangeIt() {
            var policy = policyWith(new TimeWindow(minutes(60 * 7), minutes(60 * 24 * 7)));

            assertThat(policy.nextPlayerFetch(NOW, null)).isEqualTo(NOW.plus(Duration.ofHours(6)));
        }

        @Test
        void cachedResponse_delaysTheFetchUntilItExpires() {
            var policy = policyWith(new TimeWindow(minutes(-60), minutes(60 * 24)));

            assertThat(policy.nextPlayerFetch(NOW, minutes(20))).isEqualTo(minutes(20));
        }

        @Test
        void cacheExpiringEarlier_doesNotAdvanceTheFetch() {
            assertThat(policyWith().nextPlayerFetch(NOW, minutes(1))).isEqualTo(NOW.plus(Duration.ofHours(6)));
        }
    }

    @Nested
    class Clans {

        @Test
        void usesTheClanInterval() {
            assertThat(policyWith().nextClanFetch(NOW, null)).isEqualTo(minutes(30));
        }

        @Test
        void cachedResponse_delaysTheFetchUntilItExpires() {
            assertThat(policyWith().nextClanFetch(NOW, minutes(45))).isEqualTo(minutes(45));
        }
    }

    @Nested
    class Wars {

        @Test
        void inWar_usesTheWarInterval() {
            var war = new WarStatus(WarState.IN_WAR, minutes(-60), minutes(60 * 20));

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(15));
        }

        @Test
        void inWarEndingBeforeTheNextFetch_fetchesRightAfterTheEnd() {
            var war = new WarStatus(WarState.IN_WAR, minutes(-60 * 24), minutes(10));

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(11));
        }

        @Test
        void inWarPastItsEnd_retriesAfterTheEndDelay() {
            var war = new WarStatus(WarState.IN_WAR, minutes(-60 * 24), minutes(-1));

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(1));
        }

        @Test
        void inWarEndingBeforeTheCacheExpires_stillFetchesRightAfterTheEnd() {
            var war = new WarStatus(WarState.IN_WAR, minutes(-60 * 24), minutes(10));

            assertThat(policyWith().nextWarFetch(NOW, war, minutes(30))).isEqualTo(minutes(11));
        }

        @Test
        void inPreparation_fetchesRightAfterTheStart() {
            var war = new WarStatus(WarState.PREPARATION, minutes(20), minutes(20 + 60 * 24));

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(21));
        }

        @Test
        void inLongPreparation_usesTheIdleInterval() {
            var war = new WarStatus(WarState.PREPARATION, minutes(60 * 20), minutes(60 * 44));

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(30));
        }

        @ParameterizedTest
        @EnumSource(
                value = WarState.class,
                names = {"NOT_IN_WAR", "ENDED", "UNKNOWN"})
        void withoutWarInProgress_usesTheIdleInterval(WarState state) {
            var war = new WarStatus(state, null, null);

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(30));
        }

        @Test
        void withoutWarInProgress_respectsTheCache() {
            var war = new WarStatus(WarState.NOT_IN_WAR, null, null);

            assertThat(policyWith().nextWarFetch(NOW, war, minutes(40))).isEqualTo(minutes(40));
        }

        @Test
        void inWarWithoutEndTime_usesTheWarInterval() {
            var war = new WarStatus(WarState.IN_WAR, null, null);

            assertThat(policyWith().nextWarFetch(NOW, war, null)).isEqualTo(minutes(15));
        }
    }

    @Nested
    class LeagueGroups {

        @ParameterizedTest
        @EnumSource(
                value = WarState.class,
                names = {"PREPARATION", "IN_WAR"})
        void whileTheLeagueRuns_isFetchedAtTheIdleWarInterval(WarState state) {
            assertThat(policyWith().nextLeagueGroupFetch(NOW, state, null)).isEqualTo(minutes(30));
        }

        @ParameterizedTest
        @EnumSource(
                value = WarState.class,
                names = {"PREPARATION", "IN_WAR"},
                mode = EnumSource.Mode.EXCLUDE)
        void otherwise_isFetchedAtTheUnavailableDelay(WarState state) {
            assertThat(policyWith().nextLeagueGroupFetch(NOW, state, null)).isEqualTo(minutes(6 * 60));
        }

        @Test
        void cachedResponse_delaysTheFetchUntilItExpires() {
            assertThat(policyWith().nextLeagueGroupFetch(NOW, WarState.IN_WAR, minutes(45)))
                    .isEqualTo(minutes(45));
        }

        @Test
        void afterALeagueWar_waitsUntilTheLeagueIsOver() {
            assertThat(policyWith().afterLeagueWar(NOW)).isEqualTo(NOW.plus(Duration.ofDays(10)));
        }
    }

    @Nested
    class Raids {

        @Test
        void duringAWeekend_isFetchedAtTheRaidInterval() {
            var raids = new RaidStatus(true, minutes(24 * 60));

            assertThat(policyWith().nextRaidFetch(NOW, raids, null)).isEqualTo(minutes(60));
        }

        @Test
        void shortlyBeforeAWeekendEnds_isFetchedRightAfterItsEnd() {
            var raids = new RaidStatus(true, minutes(20));

            assertThat(policyWith().nextRaidFetch(NOW, raids, null)).isEqualTo(minutes(21));
        }

        @Test
        void betweenWeekends_isFetchedAtTheIdleInterval() {
            var raids = new RaidStatus(false, minutes(-60));

            assertThat(policyWith().nextRaidFetch(NOW, raids, null)).isEqualTo(minutes(6 * 60));
        }

        @Test
        void cachedResponse_delaysTheFetchUntilItExpires() {
            var raids = new RaidStatus(true, minutes(24 * 60));

            assertThat(policyWith().nextRaidFetch(NOW, raids, minutes(90))).isEqualTo(minutes(90));
        }
    }
}
