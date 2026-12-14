package app.clanstats.api.internal;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import org.jspecify.annotations.Nullable;

/** Converts request parameters. Invalid values are bad requests. */
final class ApiParameters {

    private ApiParameters() {}

    /** Parses an ISO 8601 instant such as {@code 2026-12-22T08:00:00Z}. */
    static Instant instant(String name, String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new BadRequestException(name + " must be an ISO 8601 time in UTC, for example 2026-12-22T08:00:00Z");
        }
    }

    /** The sort key of a cursor as an instant; null without a cursor. */
    static @Nullable Instant cursorInstant(@Nullable String cursor) {
        String key = Paging.key(cursor);
        if (key == null) {
            return null;
        }
        try {
            return Instant.parse(key);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("cursor is invalid");
        }
    }

    /** Accepts tags with or without {@code #} in any case, as users type them. */
    static Tag tag(String value) {
        try {
            return Tag.parse(value);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("'" + value + "' is not a valid player or clan tag");
        }
    }
}
