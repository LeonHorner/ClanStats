package app.clanstats.donations.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.coc.Tag;
import app.clanstats.donations.internal.DonationRules.Counters;
import app.clanstats.donations.internal.DonationRules.Gain;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DonationRulesTest {

    private static final Tag A = new Tag("#2PQ0LY");
    private static final Tag B = new Tag("#8YJ2Q");
    private static final Tag C = new Tag("#9CUV");

    private static Counters counters(int donated, int received) {
        return new Counters(donated, received);
    }

    @Test
    void firstSnapshot_onlySetsTheBaseline() {
        var diff = DonationRules.diff(null, Map.of(A, counters(500, 200)));

        assertThat(diff.gains()).isEmpty();
        assertThat(diff.seasonReset()).isFalse();
    }

    @Test
    void increases_areGains() {
        var diff = DonationRules.diff(Map.of(A, counters(500, 200)), Map.of(A, counters(800, 260)));

        assertThat(diff.gains()).containsExactly(Map.entry(A, new Gain(300, 60)));
    }

    @Test
    void unchangedCounters_areNoGain() {
        var diff = DonationRules.diff(Map.of(A, counters(500, 200)), Map.of(A, counters(500, 200)));

        assertThat(diff.gains()).isEmpty();
    }

    @Test
    void aNewMember_countsFromZero() {
        var diff = DonationRules.diff(Map.of(A, counters(500, 200)), Map.of(A, counters(500, 200), B, counters(40, 0)));

        assertThat(diff.gains()).containsExactly(Map.entry(B, new Gain(40, 0)));
    }

    @Test
    void aSingleDecrease_isAClanChangeAndCountsFromZero() {
        var previous = Map.of(A, counters(500, 200), B, counters(300, 100));
        var current = Map.of(A, counters(30, 5), B, counters(310, 100));

        var diff = DonationRules.diff(previous, current);

        assertThat(diff.gains()).containsOnly(Map.entry(A, new Gain(30, 5)), Map.entry(B, new Gain(10, 0)));
        assertThat(diff.seasonReset()).isFalse();
    }

    @Test
    void aDecreaseOfReceivedOnly_resetsBothCounters() {
        var diff = DonationRules.diff(Map.of(A, counters(500, 200)), Map.of(A, counters(520, 10)));

        assertThat(diff.gains()).containsExactly(Map.entry(A, new Gain(520, 10)));
    }

    @Test
    void decreasesOfMostMembers_areASeasonReset_andEveryMemberCountsFromZero() {
        var previous = Map.of(A, counters(500, 200), B, counters(300, 100), C, counters(10, 5));
        var current = Map.of(A, counters(0, 0), B, counters(20, 0), C, counters(15, 5));

        var diff = DonationRules.diff(previous, current);

        assertThat(diff.seasonReset()).isTrue();
        assertThat(diff.gains()).containsOnly(Map.entry(B, new Gain(20, 0)), Map.entry(C, new Gain(15, 5)));
    }

    @Test
    void decreasesOfExactlyHalfTheMembers_areNoSeasonReset() {
        var previous = Map.of(A, counters(500, 200), B, counters(300, 100));
        var current = Map.of(A, counters(0, 0), B, counters(310, 100));

        var diff = DonationRules.diff(previous, current);

        assertThat(diff.seasonReset()).isFalse();
        assertThat(diff.gains()).containsExactly(Map.entry(B, new Gain(10, 0)));
    }

    @Test
    void membersWithoutDonations_doNotDecideASeasonReset() {
        var previous = Map.of(A, counters(500, 200), B, counters(0, 0), C, counters(0, 0));
        var current = Map.of(A, counters(0, 0), B, counters(0, 0), C, counters(0, 0));

        assertThat(DonationRules.diff(previous, current).seasonReset()).isTrue();
    }

    @Test
    void membersWhoLeft_haveNoGain() {
        var diff = DonationRules.diff(Map.of(A, counters(500, 200), B, counters(5, 5)), Map.of(A, counters(500, 200)));

        assertThat(diff.gains()).isEmpty();
        assertThat(diff.seasonReset()).isFalse();
    }
}
