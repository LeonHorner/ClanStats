package app.clanstats.collector.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class JobTypeTest {

    @ParameterizedTest
    @EnumSource(JobType.class)
    void of_roundTripsThroughTheStoredValue(JobType type) {
        assertThat(JobType.of(type.value())).isEqualTo(type);
    }

    @Test
    void storedValues_matchTheDatabaseConstraint() {
        assertThat(JobType.values())
                .extracting(JobType::value)
                .containsExactly("current_war", "league_war", "league_group", "clan", "capital_raids", "player");
    }

    @Test
    void priorities_preferWarsOverClansOverPlayers() {
        assertThat(JobType.LEAGUE_WAR.priority()).isEqualTo(JobType.CURRENT_WAR.priority());
        assertThat(JobType.CURRENT_WAR.priority()).isGreaterThan(JobType.LEAGUE_GROUP.priority());
        assertThat(JobType.LEAGUE_GROUP.priority()).isGreaterThan(JobType.CLAN.priority());
        assertThat(JobType.CLAN.priority()).isGreaterThan(JobType.CAPITAL_RAIDS.priority());
        assertThat(JobType.CAPITAL_RAIDS.priority()).isGreaterThan(JobType.PLAYER.priority());
        assertThat(JobType.PLAYER.priority()).isPositive();
    }

    @Test
    void of_withUnknownValue_isRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> JobType.of("war"));
    }
}
