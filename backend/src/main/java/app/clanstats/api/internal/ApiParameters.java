package app.clanstats.api.internal;

import app.clanstats.coc.Tag;

/** Converts request parameters. Invalid values are bad requests. */
final class ApiParameters {

    private ApiParameters() {}

    /** Accepts tags with or without {@code #} in any case, as users type them. */
    static Tag tag(String value) {
        try {
            return Tag.parse(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("'" + value + "' is not a valid player or clan tag");
        }
    }
}
