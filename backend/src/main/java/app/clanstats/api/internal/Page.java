package app.clanstats.api.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A page of a list: the items and the cursor of the next page, absent on the last page.
 *
 * @param <T> item type
 */
record Page<T>(List<T> items, @Nullable String nextCursor) {}
