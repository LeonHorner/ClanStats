package app.clanstats.collector.exclusions;

import app.clanstats.coc.Tag;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Players whose data is not collected ({@code clanstats}).
 *
 * @param excludedPlayers tags of the players who asked for their data to be removed, from {@code
 *     CLANSTATS_EXCLUDED_PLAYERS}
 */
@ConfigurationProperties("clanstats")
record ExclusionProperties(List<String> excludedPlayers) {

    /** The configured tags; blank entries are ignored, invalid ones fail the startup. */
    Set<Tag> tags() {
        return excludedPlayers.stream()
                .filter(entry -> !entry.isBlank())
                .map(ExclusionProperties::parse)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Tag parse(String entry) {
        try {
            return Tag.parse(entry);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "CLANSTATS_EXCLUDED_PLAYERS contains an invalid player tag: '" + entry.strip() + "'", e);
        }
    }
}
