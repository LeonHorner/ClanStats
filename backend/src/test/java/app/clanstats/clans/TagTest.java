package app.clanstats.clans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TagTest {

    @ParameterizedTest
    @CsvSource({
        "'#2PQ0LY', '#2PQ0LY'",
        "'2PQ0LY', '#2PQ0LY'",
        "'#2pq0ly', '#2PQ0LY'",
        "'  #2PQ0LY  ', '#2PQ0LY'",
        "'#2PQOLY', '#2PQ0LY'",
        "'o', '#0'",
        "'#0289PYLQGRJCUV', '#0289PYLQGRJCUV'"
    })
    void parse_normalizesInput(String input, String expected) {
        assertThat(Tag.parse(input).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "#", "#2PQ0LYA", "#2PQ 0LY", "##2PQ0LY", "#2PQ-0LY", "#ÄÖ"})
    void parse_withInvalidInput_isRejected(String input) {
        assertThatIllegalArgumentException().isThrownBy(() -> Tag.parse(input));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2PQ0LY", "#2pq0ly"})
    void constructor_withNonNormalizedValue_isRejected(String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Tag(value));
    }

    @Test
    void urlEncoded_escapesTheHashSign() {
        assertThat(Tag.parse("#2PQ0LY").urlEncoded()).isEqualTo("%232PQ0LY");
    }

    @Test
    void toString_returnsTheTag() {
        assertThat(Tag.parse("2pq0ly")).hasToString("#2PQ0LY");
    }
}
