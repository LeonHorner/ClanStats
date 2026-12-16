package app.clanstats.schema;

import static app.clanstats.jooq.Tables.DONATION_COUNTERS;
import static app.clanstats.jooq.Tables.DONATION_GAINS;
import static app.clanstats.jooq.Tables.PLAYERS;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DonationsSchemaIT extends SchemaTest {

    private void gain(int donated, int received, OffsetDateTime from, OffsetDateTime to) {
        dsl.insertInto(DONATION_GAINS)
                .set(DONATION_GAINS.CLAN_ID, clan("#8YJ2Q"))
                .set(DONATION_GAINS.PLAYER_ID, player("#2PQ0LY"))
                .set(DONATION_GAINS.OBSERVED_FROM, from)
                .set(DONATION_GAINS.OBSERVED_TO, to)
                .set(DONATION_GAINS.DONATED, donated)
                .set(DONATION_GAINS.RECEIVED, received)
                .execute();
    }

    private void counters(int donated, int received) {
        dsl.insertInto(DONATION_COUNTERS)
                .set(DONATION_COUNTERS.CLAN_ID, clan("#8YJ2Q"))
                .set(DONATION_COUNTERS.PLAYER_ID, player("#2PQ0LY"))
                .set(DONATION_COUNTERS.OBSERVED_AT, T0)
                .set(DONATION_COUNTERS.DONATED, donated)
                .set(DONATION_COUNTERS.RECEIVED, received)
                .execute();
    }

    @Test
    void deletingAPlayer_deletesTheirGains() {
        gain(1, 0, T0, T0.plusHours(1));

        dsl.deleteFrom(PLAYERS).execute();

        assertThat(dsl.fetchCount(DONATION_GAINS)).isZero();
    }

    @ParameterizedTest
    @CsvSource({"1,0", "0,1"})
    void gain_ofOneTroop_isAccepted(int donated, int received) {
        assertAccepted(() -> gain(donated, received, T0, T0.plusMinutes(5)));
    }

    @Test
    void gain_withoutTroops_isRejected() {
        assertRejectedBy("ck_donation_gains_not_empty", () -> gain(0, 0, T0, T0.plusMinutes(5)));
    }

    @Test
    void gain_withNegativeDonations_isRejected() {
        assertRejectedBy("ck_donation_gains_donated", () -> gain(-1, 5, T0, T0.plusMinutes(5)));
    }

    @Test
    void gain_withNegativeReceived_isRejected() {
        assertRejectedBy("ck_donation_gains_received", () -> gain(5, -1, T0, T0.plusMinutes(5)));
    }

    @Test
    void gain_observedWhenItsIntervalStarts_isRejected() {
        assertRejectedBy("ck_donation_gains_observed_after_from", () -> gain(5, 0, T0, T0));
    }

    @Test
    void counters_ofZero_areAccepted() {
        assertAccepted(() -> counters(0, 0));
    }

    @Test
    void negativeCounters_areRejected() {
        assertRejectedBy("ck_donation_counters_donated", () -> counters(-1, 0));
    }

    @Test
    void negativeReceivedCounters_areRejected() {
        assertRejectedBy("ck_donation_counters_received", () -> counters(0, -1));
    }
}
