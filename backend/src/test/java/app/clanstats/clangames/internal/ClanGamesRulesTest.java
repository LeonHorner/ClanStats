package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.clangames.internal.ClanGamesRules.Assignment;
import app.clanstats.clangames.internal.ClanGamesRules.Event;
import app.clanstats.clangames.internal.ClanGamesRules.Observation;
import app.clanstats.clangames.internal.ClanGamesRules.Phase;
import app.clanstats.clangames.internal.ClanGamesRules.Result;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClanGamesRulesTest {

    private static final Instant START = Instant.parse("2026-12-22T08:00:00Z");
    private static final Instant END = Instant.parse("2026-12-28T08:00:00Z");
    private static final Event EVENT = new Event(1, START, END, 10_000);
    private static final Event NEXT =
            new Event(2, Instant.parse("2027-01-22T08:00:00Z"), Instant.parse("2027-01-28T08:00:00Z"), 10_000);

    private final ClanGamesRules rules = new ClanGamesRules(Duration.ofDays(1), Duration.ofDays(2));

    private static Instant hours(Instant from, long hours) {
        return from.plus(Duration.ofHours(hours));
    }

    private static Observation obs(long value, Instant at) {
        return new Observation(value, at);
    }

    @Nested
    class Assign {

        @Test
        void insideTheEvent_counts() {
            assertThat(rules.assign(List.of(EVENT, NEXT), hours(START, 24)))
                    .containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }

        @Test
        void atTheStart_counts() {
            assertThat(rules.assign(List.of(EVENT), START)).containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }

        @Test
        void justBeforeTheStart_isABaselineCandidate() {
            assertThat(rules.assign(List.of(EVENT), START.minusSeconds(1)))
                    .containsExactly(new Assignment(EVENT, Phase.BEFORE_START));
        }

        @Test
        void atTheStartOfTheBaselineWindow_isABaselineCandidate() {
            assertThat(rules.assign(List.of(EVENT), hours(START, -24)))
                    .containsExactly(new Assignment(EVENT, Phase.BEFORE_START));
        }

        @Test
        void beforeTheBaselineWindow_isIgnored() {
            assertThat(rules.assign(List.of(EVENT), hours(START, -24).minusSeconds(1)))
                    .isEmpty();
        }

        @Test
        void atTheEnd_stillCountsAsFinalValue() {
            assertThat(rules.assign(List.of(EVENT), END)).containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }

        @Test
        void justBeforeTheSettleWindowEnds_stillCounts() {
            assertThat(rules.assign(List.of(EVENT), hours(END, 48).minusSeconds(1)))
                    .containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }

        @Test
        void afterTheSettleWindow_isIgnored() {
            assertThat(rules.assign(List.of(EVENT), hours(END, 48))).isEmpty();
        }

        @Test
        void withinTheSettleWindowAndTheNextBaselineWindow_servesBothEvents() {
            var next = new Event(2, hours(END, 24), hours(END, 24 * 7), 4_000);

            assertThat(rules.assign(List.of(EVENT, next), hours(END, 12)))
                    .containsExactly(new Assignment(EVENT, Phase.COUNTING), new Assignment(next, Phase.BEFORE_START));
        }

        @Test
        void atTheNextStart_countsOnlyForTheNextEvent() {
            var next = new Event(2, hours(END, 24), hours(END, 24 * 7), 4_000);

            assertThat(rules.assign(List.of(EVENT, next), next.start()))
                    .containsExactly(new Assignment(next, Phase.COUNTING));
        }

        @Test
        void beforeThePreviousEventEnded_isNoBaselineForTheNext() {
            var next = new Event(2, hours(END, 12), hours(END, 24 * 7), 4_000);

            assertThat(rules.assign(List.of(EVENT, next), END.minusSeconds(1)))
                    .containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }

        @Test
        void withEventsInAnyOrder_findsTheSameAssignments() {
            assertThat(rules.assign(List.of(NEXT, EVENT), hours(START, 1)))
                    .containsExactly(new Assignment(EVENT, Phase.COUNTING));
        }
    }

    @Nested
    class Merge {

        @Test
        void firstObservationDuringTheEvent_onlySetsTheBaseline() {
            var result = rules.merge(EVENT, null, obs(150_000, hours(START, 30)), Phase.COUNTING);

            assertThat(result).contains(new Result(obs(150_000, hours(START, 30)), obs(150_000, hours(START, 30)), 0));
        }

        @Test
        void regularGain_isCredited() {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, 1)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(3_500, hours(START, 5)), Phase.COUNTING);

            assertThat(result).map(Result::points).contains(2_500);
        }

        @ParameterizedTest
        @CsvSource({"9999, 9999", "10000, 10000", "10001, 10000", "250000, 10000"})
        void gains_areCappedAtTheEventCap(long gain, int points) {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, -1)), Phase.BEFORE_START)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_000 + gain, hours(START, 5)), Phase.COUNTING);

            assertThat(result).map(Result::points).contains(points);
        }

        @Test
        void baselineBeforeTheStart_creditsEverythingEarnedDuringTheEvent() {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, -2)), Phase.BEFORE_START)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_400, hours(START, 1)), Phase.COUNTING);

            assertThat(result).contains(new Result(obs(1_000, hours(START, -2)), obs(1_400, hours(START, 1)), 400));
        }

        @Test
        void laterObservationBeforeTheStart_replacesTheBaseline() {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, -20)), Phase.BEFORE_START)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_000, hours(START, -1)), Phase.BEFORE_START);

            assertThat(result).map(Result::baseline).contains(obs(1_000, hours(START, -1)));
        }

        @Test
        void observationBeforeTheStartArrivingLate_replacesABaselineFromDuringTheEvent() {
            var current = rules.merge(EVENT, null, obs(1_400, hours(START, 2)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_000, hours(START, -1)), Phase.BEFORE_START);

            assertThat(result).contains(new Result(obs(1_000, hours(START, -1)), obs(1_400, hours(START, 2)), 400));
        }

        @Test
        void earlierObservationDuringTheEventArrivingLate_becomesTheBaseline() {
            var current = rules.merge(EVENT, null, obs(1_400, hours(START, 5)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_100, hours(START, 2)), Phase.COUNTING);

            assertThat(result).contains(new Result(obs(1_100, hours(START, 2)), obs(1_400, hours(START, 5)), 300));
        }

        @Test
        void olderObservation_doesNotReplaceTheLatest() {
            var first = rules.merge(EVENT, null, obs(1_000, hours(START, -1)), Phase.BEFORE_START)
                    .orElseThrow();
            var current = rules.merge(EVENT, first, obs(1_500, hours(START, 5)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_200, hours(START, 3)), Phase.COUNTING);

            assertThat(result).contains(current);
        }

        @Test
        void sameObservationTwice_changesNothing() {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, -1)), Phase.BEFORE_START)
                    .orElseThrow();
            var gained = rules.merge(EVENT, current, obs(1_300, hours(START, 2)), Phase.COUNTING)
                    .orElseThrow();

            assertThat(rules.merge(EVENT, gained, obs(1_300, hours(START, 2)), Phase.COUNTING))
                    .contains(gained);
        }

        @Test
        void decreasingCounter_isIgnored() {
            var current = rules.merge(EVENT, null, obs(1_500, hours(START, 1)), Phase.COUNTING)
                    .orElseThrow();

            assertThat(rules.merge(EVENT, current, obs(1_400, hours(START, 3)), Phase.COUNTING))
                    .isEmpty();
        }

        @Test
        void olderObservationWithAHigherValue_isIgnored() {
            var current = rules.merge(EVENT, null, obs(1_500, hours(START, 3)), Phase.COUNTING)
                    .orElseThrow();

            assertThat(rules.merge(EVENT, current, obs(1_600, hours(START, -1)), Phase.BEFORE_START))
                    .isEmpty();
        }

        @Test
        void earlierObservationWithTheSameValue_isAccepted() {
            var current = rules.merge(EVENT, null, obs(1_400, hours(START, 5)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_400, hours(START, 2)), Phase.COUNTING);

            assertThat(result).map(Result::baseline).contains(obs(1_400, hours(START, 2)));
        }

        @Test
        void laterObservationWithTheSameValue_isAccepted() {
            var current = rules.merge(EVENT, null, obs(1_400, hours(START, 2)), Phase.COUNTING)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(1_400, hours(START, 5)), Phase.COUNTING);

            assertThat(result).map(Result::latest).contains(obs(1_400, hours(START, 5)));
        }

        @Test
        void finalValueAfterTheEnd_isCredited() {
            var current = rules.merge(EVENT, null, obs(1_000, hours(START, -1)), Phase.BEFORE_START)
                    .orElseThrow();

            var result = rules.merge(EVENT, current, obs(5_000, hours(END, 1)), Phase.COUNTING);

            assertThat(result).map(Result::points).contains(4_000);
        }

        @Test
        void observationsInAnyOrder_giveTheSameResult() {
            var observations = List.of(
                    obs(1_000, hours(START, -3)),
                    obs(1_100, hours(START, -1)),
                    obs(1_600, hours(START, 4)),
                    obs(2_100, hours(START, 30)),
                    obs(2_900, hours(END, 2)));

            Result forward = replay(observations);
            Result backward = replay(observations.reversed());

            assertThat(backward).isEqualTo(forward);
            assertThat(forward.points()).isEqualTo(1_800);
        }

        private Result replay(List<Observation> observations) {
            Result result = null;
            for (Observation observation : observations) {
                Phase phase = observation.at().isBefore(START) ? Phase.BEFORE_START : Phase.COUNTING;
                result = rules.merge(EVENT, result, observation, phase).orElse(result);
            }
            return java.util.Objects.requireNonNull(result);
        }
    }
}
