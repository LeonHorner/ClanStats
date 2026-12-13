package app.clanstats.clans;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A player or clan tag in normalized form: {@code #} followed by the characters the game uses. Tags
 * identify players and clans permanently.
 */
public record Tag(String value) {

    private static final Pattern NORMALIZED = Pattern.compile("#[0289PYLQGRJCUV]+");

    public Tag {
        if (!NORMALIZED.matcher(value).matches()) {
            throw new IllegalArgumentException("Not a normalized player or clan tag: '" + value + "'");
        }
    }

    /**
     * Normalizes user or configuration input: trims, upper-cases, replaces the letter O with zero and
     * adds a missing {@code #}.
     */
    public static Tag parse(String input) {
        String normalized = input.strip().toUpperCase(Locale.ROOT).replace('O', '0');
        return new Tag(normalized.startsWith("#") ? normalized : "#" + normalized);
    }

    /** The tag for use in a URL path, with {@code #} encoded as {@code %23}. */
    public String urlEncoded() {
        return "%23" + value.substring(1);
    }

    @Override
    public String toString() {
        return value;
    }
}
