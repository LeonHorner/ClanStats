package app.clanstats.api.internal;

import app.clanstats.clans.ClanQueries.PlayerPosition;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import org.jspecify.annotations.Nullable;

/** Converts request parameters. Invalid values are bad requests. */
final class ApiParameters {

    static final int MIN_SEARCH_LENGTH = 2;
    static final int MAX_SEARCH_LENGTH = 50;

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

    /** The text of a search without surrounding spaces; too short or too long texts are bad requests. */
    static String searchText(String value) {
        String text = value.strip();
        if (text.length() < MIN_SEARCH_LENGTH || text.length() > MAX_SEARCH_LENGTH) {
            throw new BadRequestException(
                    "query must have between " + MIN_SEARCH_LENGTH + " and " + MAX_SEARCH_LENGTH + " characters");
        }
        return text;
    }

    /** The cursor key of a player in a list ordered by name and tag. A tag never contains a space. */
    static String playerKey(String name, Tag tag) {
        return tag.value() + " " + name;
    }

    /** The position a cursor made from {@link #playerKey} stands for; null without a cursor. */
    static @Nullable PlayerPosition cursorPlayer(@Nullable String cursor) {
        String key = Paging.key(cursor);
        if (key == null) {
            return null;
        }
        int space = key.indexOf(' ');
        if (space < 0) {
            throw new BadRequestException("cursor is invalid");
        }
        try {
            return new PlayerPosition(key.substring(space + 1), new Tag(key.substring(0, space)));
        } catch (IllegalArgumentException e) {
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
