package app.clanstats.collector.exclusions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.coc.Tag;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExclusionPropertiesTest {

    @Test
    void tags_normalizesTheConfiguredTags() {
        var properties = new ExclusionProperties(List.of(" p2y ", "#QG8", "#P2Y"));

        assertThat(properties.tags()).containsExactlyInAnyOrder(new Tag("#P2Y"), new Tag("#QG8"));
    }

    @Test
    void tags_ignoresBlankEntries() {
        assertThat(new ExclusionProperties(List.of("", "  ")).tags()).isEmpty();
    }

    @Test
    void tags_withAnInvalidTag_failsWithTheVariableName() {
        var properties = new ExclusionProperties(List.of("#P2Y", " #ABC "));

        assertThatThrownBy(properties::tags)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("CLANSTATS_EXCLUDED_PLAYERS contains an invalid player tag: '#ABC'");
    }
}
