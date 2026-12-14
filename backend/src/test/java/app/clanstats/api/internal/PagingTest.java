package app.clanstats.api.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PagingTest {

    @ParameterizedTest
    @NullSource
    void limit_withoutValue_isTheDefault(@Nullable Integer limit) {
        assertThat(Paging.limit(limit)).isEqualTo(20);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 20, 100})
    void limit_withinBounds_isKept(int limit) {
        assertThat(Paging.limit(limit)).isEqualTo(limit);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 101})
    void limit_outOfBounds_isABadRequest(int limit) {
        assertThatThrownBy(() -> Paging.limit(limit))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("limit")
                .hasMessageContaining("1")
                .hasMessageContaining("100");
    }

    @Test
    void cursor_roundTripsItsKey() {
        String cursor = Paging.cursor("2026-12-13T12:00:00Z|42");

        assertThat(cursor).doesNotContain("|").doesNotContain("=");
        assertThat(Paging.key(cursor)).isEqualTo("2026-12-13T12:00:00Z|42");
    }

    @ParameterizedTest
    @NullSource
    void key_withoutCursor_isNull(@Nullable String cursor) {
        assertThat(Paging.key(cursor)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "!!!", "not base64 at all"})
    void key_ofAMalformedCursor_isABadRequest(String cursor) {
        assertThatThrownBy(() -> Paging.key(cursor))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cursor");
    }

    @Test
    void page_withMoreItemsThanTheLimit_pointsToTheNextPage() {
        var page = Paging.page(List.of("a", "b", "c"), 2, key -> key, String::toUpperCase);

        assertThat(page.items()).containsExactly("A", "B");
        assertThat(Paging.key(page.nextCursor())).isEqualTo("b");
    }

    @Test
    void page_withExactlyTheLimit_isTheLastPage() {
        var page = Paging.page(List.of("a", "b"), 2, key -> key, String::toUpperCase);

        assertThat(page.items()).containsExactly("A", "B");
        assertThat(page.nextCursor()).isNull();
    }
}
