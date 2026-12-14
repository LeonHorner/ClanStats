package app.clanstats.donations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DonationSeasonsTest {

    @Test
    void monthOf_isTheFirstDayOfTheUtcMonth() {
        assertThat(DonationSeasons.monthOf(Instant.parse("2026-12-31T23:59:59Z")))
                .isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(DonationSeasons.monthOf(Instant.parse("2027-01-01T00:00:00Z")))
                .isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void start_isMidnightUtc() {
        assertThat(DonationSeasons.start(LocalDate.of(2026, 12, 1))).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void startBefore_anEndWithinAMonth_isThatMonth() {
        assertThat(DonationSeasons.startBefore(Instant.parse("2026-12-24T12:00:00Z")))
                .isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void startBefore_anEndAtTheStartOfAMonth_isThePreviousMonth() {
        assertThat(DonationSeasons.startBefore(Instant.parse("2026-12-01T00:00:00Z")))
                .isEqualTo(Instant.parse("2026-11-01T00:00:00Z"));
    }
}
