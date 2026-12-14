package app.clanstats.families.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Clan families of the installation ({@code clanstats.families}).
 *
 * @param families the families; each clan belongs to at most one
 */
@ConfigurationProperties("clanstats")
record FamiliesProperties(@Nullable List<FamilyProperties> families) {

    FamiliesProperties {
        families = families == null ? List.of() : List.copyOf(families);
    }

    /**
     * A family.
     *
     * @param id identifies the family in URLs: lower-case letters, digits and hyphens
     * @param name the name shown to users
     * @param clans tags of its clans, with or without {@code #}
     */
    record FamilyProperties(
            @Nullable String id,
            @Nullable String name,
            @Nullable List<String> clans) {}
}
