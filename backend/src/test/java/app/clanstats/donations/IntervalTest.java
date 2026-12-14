package app.clanstats.donations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class IntervalTest {

    private static Instant at(String time) {
        return Instant.parse(time);
    }

    @Test
    void start_alignsToTheUtcHourDayMondayOrMonth() {
        Instant time = at("2026-12-24T12:34:56Z");

        assertThat(Interval.HOUR.start(time)).isEqualTo(at("2026-12-24T12:00:00Z"));
        assertThat(Interval.DAY.start(time)).isEqualTo(at("2026-12-24T00:00:00Z"));
        assertThat(Interval.WEEK.start(time)).isEqualTo(at("2026-12-21T00:00:00Z"));
        assertThat(Interval.MONTH.start(time)).isEqualTo(at("2026-12-01T00:00:00Z"));
    }

    @Test
    void start_ofABoundary_isTheBoundaryItself() {
        assertThat(Interval.WEEK.start(at("2026-12-21T00:00:00Z"))).isEqualTo(at("2026-12-21T00:00:00Z"));
    }

    @Test
    void next_addsOneIntervalAcrossMonthsOfDifferentLength() {
        assertThat(Interval.MONTH.next(at("2027-01-01T00:00:00Z"))).isEqualTo(at("2027-02-01T00:00:00Z"));
        assertThat(Interval.MONTH.next(at("2027-02-01T00:00:00Z"))).isEqualTo(at("2027-03-01T00:00:00Z"));
        assertThat(Interval.WEEK.next(at("2026-12-21T00:00:00Z"))).isEqualTo(at("2026-12-28T00:00:00Z"));
    }

    @Test
    void starts_coverThePeriodIncludingPartialBucketsAtItsEdges() {
        assertThat(Interval.DAY.starts(at("2026-12-01T12:00:00Z"), at("2026-12-03T06:00:00Z"), 100))
                .containsExactly(at("2026-12-01T00:00:00Z"), at("2026-12-02T00:00:00Z"), at("2026-12-03T00:00:00Z"));
    }

    @Test
    void starts_ofAPeriodEndingAtABoundary_excludeTheBucketStartingThere() {
        assertThat(Interval.DAY.starts(at("2026-12-01T00:00:00Z"), at("2026-12-03T00:00:00Z"), 100))
                .containsExactly(at("2026-12-01T00:00:00Z"), at("2026-12-02T00:00:00Z"));
    }

    @Test
    void starts_upToTheLimit_areAccepted() {
        assertThat(Interval.HOUR.starts(at("2026-12-01T00:00:00Z"), at("2026-12-01T03:00:00Z"), 3))
                .hasSize(3);
    }

    @Test
    void starts_aboveTheLimit_areRejected() {
        assertThatThrownBy(() -> Interval.HOUR.starts(at("2026-12-01T00:00:00Z"), at("2026-12-01T03:00:01Z"), 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void defaultFrom_coversRecentBucketsEndingWithTheCurrentOne() {
        Instant now = at("2026-12-24T12:34:56Z");

        assertThat(Interval.HOUR.defaultFrom(now)).isEqualTo(at("2026-12-22T13:00:00Z"));
        assertThat(Interval.DAY.defaultFrom(now)).isEqualTo(at("2026-11-25T00:00:00Z"));
        assertThat(Interval.WEEK.defaultFrom(now)).isEqualTo(at("2026-06-29T00:00:00Z"));
        assertThat(Interval.MONTH.defaultFrom(now)).isEqualTo(at("2026-01-01T00:00:00Z"));
    }

    @Test
    void parse_acceptsTheLowerCaseNames() {
        assertThat(Interval.parse("week")).contains(Interval.WEEK);
        assertThat(Interval.parse("quarter")).isEmpty();
        assertThat(Interval.parse("WEEK")).isEmpty();
    }
}
