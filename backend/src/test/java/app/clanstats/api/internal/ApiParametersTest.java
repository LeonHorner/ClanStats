package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.clans.ClanQueries.PlayerPosition;
import app.clanstats.coc.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApiParametersTest {

    @ParameterizedTest
    @ValueSource(strings = {"#2PQ0LY", "2PQ0LY", "2pq0ly", " #2pqoly "})
    void tag_acceptsTagsAsUsersTypeThem(String value) {
        assertThat(ApiParameters.tag(value)).isEqualTo(new Tag("#2PQ0LY"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "#", "not-a-tag", "#ABC"})
    void tag_withInvalidValue_isABadRequestNamingTheValue(String value) {
        assertThatThrownBy(() -> ApiParameters.tag(value))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("'" + value + "' is not a valid player or clan tag");
    }

    @Test
    void searchText_dropsSurroundingSpaces() {
        assertThat(ApiParameters.searchText("  Moos bart ")).isEqualTo("Moos bart");
    }

    @Test
    void searchText_mayHaveTwoToFiftyCharacters() {
        assertThat(ApiParameters.searchText("ab")).isEqualTo("ab");
        assertThat(ApiParameters.searchText("a".repeat(50))).hasSize(50);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " a ", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void searchText_outsideTheseLengths_isABadRequest(String value) {
        assertThatThrownBy(() -> ApiParameters.searchText(value))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("query must have between 2 and 50 characters");
    }

    @Test
    void cursorPlayer_isThePositionTheKeyWasMadeFrom() {
        String cursor = Paging.cursor(ApiParameters.playerKey("Moos #2PQ bart", new Tag("#8YJ2Q")));

        assertThat(ApiParameters.cursorPlayer(cursor))
                .isEqualTo(new PlayerPosition("Moos #2PQ bart", new Tag("#8YJ2Q")));
        assertThat(ApiParameters.cursorPlayer(null)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"#8YJ2Q", "no-tag Moosbart", " Moosbart"})
    void cursorPlayer_withAnotherKey_isABadRequest(String key) {
        assertThatThrownBy(() -> ApiParameters.cursorPlayer(Paging.cursor(key)))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("cursor is invalid");
    }
}
