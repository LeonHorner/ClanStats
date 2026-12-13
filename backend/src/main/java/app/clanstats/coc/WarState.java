package app.clanstats.coc;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** State of a clan's current regular war. */
public enum WarState {
    NOT_IN_WAR,
    PREPARATION,
    IN_WAR,
    ENDED,
    /** Matchmaking, an error state or a value this version does not know. */
    UNKNOWN;

    /**
     * Parses observed ({@code inWar}) and documented ({@code IN_WAR}) spellings, ignoring case and
     * underscores.
     */
    public static WarState parse(@Nullable String value) {
        if (value == null) {
            return UNKNOWN;
        }
        return switch (value.replace("_", "").toLowerCase(Locale.ROOT)) {
            case "notinwar" -> NOT_IN_WAR;
            case "preparation" -> PREPARATION;
            case "inwar", "war" -> IN_WAR;
            case "warended", "ended" -> ENDED;
            default -> UNKNOWN;
        };
    }
}
