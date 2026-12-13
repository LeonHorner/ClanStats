package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeyTest {

    @Test
    void toString_neverContainsTheSecret() {
        var key = new ApiKey(2, "secret-value-123");

        assertThat(key.toString()).doesNotContain("secret").isEqualTo("ApiKey[2]");
    }

    @Test
    void authorizationHeader_usesTheBearerScheme() {
        assertThat(new ApiKey(1, "abc").authorizationHeader()).isEqualTo("Bearer abc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void constructor_withBlankSecret_isRejected(String secret) {
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiKey(1, secret));
    }
}
