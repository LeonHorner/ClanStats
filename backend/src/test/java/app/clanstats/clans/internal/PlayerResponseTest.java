package app.clanstats.clans.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class PlayerResponseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void parse_readsTagNameAndTownHall() {
        assertThat(PlayerResponse.parse(JSON.readTree(Fixtures.read("player.json"))))
                .contains(new PlayerResponse(new Tag("#8YJ2Q"), "Leader Example", 16));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"name\":\"No tag\",\"townHallLevel\":10}",
                "{\"tag\":\"#8YJ2Q\",\"townHallLevel\":10}",
                "{\"tag\":\"#8YJ2Q\",\"name\":\"No town hall\"}",
                "{\"tag\":\"#BAD\",\"name\":\"Bad tag\",\"townHallLevel\":10}"
            })
    void parse_withIncompleteData_isEmpty(String body) {
        assertThat(PlayerResponse.parse(JSON.readTree(body))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void role_roundTripsThroughItsStoredValue(Role role) {
        assertThat(Role.of(role.value())).isEqualTo(role);
    }

    @Test
    void role_withUnknownStoredValue_isRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> Role.of("admin"));
    }
}
