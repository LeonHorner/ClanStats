package app.clanstats.coc;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A player or clan tag in normalized form: {@code #} followed by the characters the game uses. Tags
 * identify players and clans permanently.
 */
public record Tag(String value) {

    private static final Pattern NORMALIZED = Pattern.compile("#[0289PYLQGRJCUV]+");

    /**
     * Stands for a player whose data was removed on request, where another player's data refers to
     * them (for example the target of an attack). No real tag starts with {@code 0}.
     */
    public static final Tag REMOVED_PLAYER = new Tag("#0");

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
