package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.clangames.internal.ClanGamesProperties.TargetProperties;
import app.clanstats.clangames.internal.ClanGamesProperties.TownHallProperties;
import app.clanstats.clangames.internal.ClanGamesTargets.Target;
import app.clanstats.clangames.internal.ClanGamesTargets.TownHallPoints;
import app.clanstats.coc.Tag;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClanGamesPropertiesTest {

    private static final Instant VALID_FROM = Instant.parse("2027-01-22T08:00:00Z");

    @Test
    void target_withAClanAsUsersTypeIt_becomesATargetOfThatClan() {
        var properties = new TargetProperties("2pq0ly", VALID_FROM, 1_000, List.of(new TownHallProperties(12, 2_000)));

        assertThat(properties.toTarget())
                .isEqualTo(new Target(new Tag("#2PQ0LY"), VALID_FROM, 1_000, List.of(new TownHallPoints(12, 2_000))));
    }

    @Test
    @SuppressWarnings("NullAway") // Configuration binding passes null for a missing list.
    void target_withoutClanOrTownHalls_isADefaultWithBasePointsOnly() {
        assertThat(new TargetProperties(null, VALID_FROM, 1, null).toTarget())
                .isEqualTo(new Target(null, VALID_FROM, 1, List.of()));
    }

    @Test
    void target_withoutPoints_isRejected() {
        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 0, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void target_listingATownHallLevelTwice_isRejected() {
        var entries = List.of(new TownHallProperties(12, 2_000), new TownHallProperties(12, 3_000));

        assertThatThrownBy(() -> new TargetProperties(null, VALID_FROM, 1_000, entries))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void townHallEntry_fromLevelOneWithOnePoint_isAccepted() {
        assertThat(new TownHallProperties(1, 1).points()).isEqualTo(1);
    }

    @Test
    void townHallEntry_belowLevelOne_isRejected() {
        assertThatThrownBy(() -> new TownHallProperties(0, 1_000)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void townHallEntry_withoutPoints_isRejected() {
        assertThatThrownBy(() -> new TownHallProperties(12, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("NullAway") // Configuration binding passes null for missing lists.
    void missingEventsAndTargets_areEmpty() {
        var properties = new ClanGamesProperties(Duration.ofDays(1), Duration.ofDays(2), null, null);

        assertThat(properties.events()).isEmpty();
        assertThat(properties.targets()).isEmpty();
    }
}
