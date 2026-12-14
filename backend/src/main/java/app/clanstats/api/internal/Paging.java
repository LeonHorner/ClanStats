package app.clanstats.api.internal;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The pagination convention of {@code /api/v1}: lists take {@code limit} (1–100, default 20) and
 * an opaque {@code cursor}; responses contain the items and the cursor of the next page, if any.
 * Cursors encode the sort key of the last item (keyset pagination), so pages stay stable while
 * new data arrives.
 */
final class Paging {

    static final int DEFAULT_LIMIT = 20;
    static final int MAX_LIMIT = 100;

    private Paging() {}

    static int limit(@Nullable Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new BadRequestException("limit must be between 1 and " + MAX_LIMIT);
        }
        return limit;
    }

    /**
     * Builds a page from up to {@code limit + 1} fetched items: the extra item only shows that a
     * next page exists, whose cursor is the key of the last item on this page.
     */
    static <V, T> Page<T> page(List<V> fetched, int limit, Function<V, String> key, Function<V, T> mapper) {
        List<V> items = fetched.size() > limit ? fetched.subList(0, limit) : fetched;
        String next = fetched.size() > limit ? cursor(key.apply(items.getLast())) : null;
        return new Page<>(items.stream().map(mapper).toList(), next);
    }

    /** Encodes the sort key of the last item of a page as the cursor of the next page. */
    static String cursor(String key) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key.getBytes(StandardCharsets.UTF_8));
    }

    /** Decodes a cursor into the sort key it was created from; null without a cursor. */
    static @Nullable String key(@Nullable String cursor) {
        if (cursor == null) {
            return null;
        }
        try {
            String key = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            if (key.isEmpty()) {
                throw new BadRequestException("cursor is invalid");
            }
            return key;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("cursor is invalid");
        }
    }
}
