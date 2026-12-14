package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.coc.Tag;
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
}
