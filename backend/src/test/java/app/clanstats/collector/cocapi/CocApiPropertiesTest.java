package app.clanstats.collector.cocapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class CocApiPropertiesTest {

    private static CocApiProperties withKeys(List<String> keys) {
        return new CocApiProperties(
                URI.create("https://api.example.test/v1"),
                keys,
                10.0,
                10,
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                Duration.ofSeconds(30));
    }

    @Test
    void apiKeys_areNumberedFromOneAfterDroppingBlankEntries() {
        var properties = withKeys(List.of(" first-secret ", "", "  ", "second-secret"));

        assertThat(properties.apiKeys()).containsExactly(new ApiKey(1, "first-secret"), new ApiKey(2, "second-secret"));
    }

    @Test
    void toString_showsOnlyTheNumberOfKeys() {
        var properties = withKeys(List.of("first-secret", "second-secret"));

        assertThat(properties.toString()).doesNotContain("secret").contains("keys=2");
    }
}
