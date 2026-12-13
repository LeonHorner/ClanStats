package app.clanstats.clangames.internal;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.Fixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class GamesChampionTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void value_readsTheLifetimeTotal() {
        assertThat(GamesChampion.value(JSON.readTree(Fixtures.read("player.json"))))
                .hasValue(152340);
    }

    @Test
    void value_ofZero_isAValidTotal() {
        var player = JSON.readTree("{\"achievements\":[{\"name\":\"Games Champion\",\"value\":0}]}");

        assertThat(GamesChampion.value(player)).hasValue(0);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"achievements\":[]}",
                "{\"achievements\":[{\"name\":\"Gold Grab\",\"value\":5}]}",
                "{\"achievements\":[{\"name\":\"Games Champion\"}]}",
                "{\"achievements\":[{\"name\":\"Games Champion\",\"value\":\"152340\"}]}",
                "{\"achievements\":[{\"name\":\"Games Champion\",\"value\":1.5}]}",
                "{\"achievements\":[{\"name\":\"Games Champion\",\"value\":-1}]}",
                "{\"achievements\":[{\"name\":{\"en\":\"Games Champion\"},\"value\":5}]}",
                "{\"achievements\":{\"name\":\"Games Champion\",\"value\":5}}"
            })
    void value_withMissingOrMalformedData_isEmpty(String body) {
        assertThat(GamesChampion.value(JSON.readTree(body))).isEmpty();
    }
}
