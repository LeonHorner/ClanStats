package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import app.clanstats.coc.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class PlayerSnapshotTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void parse_readsPlayerClanAndCounter() {
        var player = PlayerSnapshot.parse(JSON.readTree(Fixtures.read("player.json")))
                .orElseThrow();

        assertThat(player.tag()).isEqualTo(new Tag("#8YJ2Q"));
        assertThat(player.name()).isEqualTo("Leader Example");
        assertThat(player.townHallLevel()).isEqualTo(16);
        assertThat(player.clan())
                .isEqualTo(new PlayerSnapshot.ClanRef(
                        new Tag("#2PQ0LY"), "Example Clan", "https://example.test/badges/70/example.png"));
        assertThat(player.gamesChampion()).hasValue(152340);
    }

    @Test
    void parse_withoutClan_hasNoClan() {
        var player = PlayerSnapshot.parse(
                        JSON.readTree("{\"tag\":\"#8YJ2Q\",\"name\":\"Solo\",\"townHallLevel\":9,\"achievements\":[]}"))
                .orElseThrow();

        assertThat(player.clan()).isNull();
        assertThat(player.gamesChampion()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"tag\":\"#8YJ2Q\",\"name\":\"Bad clan\",\"townHallLevel\":9,\"clan\":{\"tag\":\"#BAD\",\"name\":\"X\"}}",
                "{\"tag\":\"#8YJ2Q\",\"name\":\"No clan name\",\"townHallLevel\":9,\"clan\":{\"tag\":\"#2PQ0LY\"}}"
            })
    void parse_withIncompleteClan_hasNoClan(String body) {
        assertThat(PlayerSnapshot.parse(JSON.readTree(body)).orElseThrow().clan())
                .isNull();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"name\":\"No tag\",\"townHallLevel\":9}",
                "{\"tag\":\"#8YJ2Q\",\"townHallLevel\":9}",
                "{\"tag\":\"#8YJ2Q\",\"name\":\"No town hall\"}"
            })
    void parse_withIncompletePlayer_isEmpty(String body) {
        assertThat(PlayerSnapshot.parse(JSON.readTree(body))).isEmpty();
    }
}
