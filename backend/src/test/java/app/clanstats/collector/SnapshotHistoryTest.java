package app.clanstats.collector;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class SnapshotHistoryTest {

    private static final Instant OLDEST = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void requireSnapshotsSince_theOldestSnapshot_passes() {
        assertThatCode(() -> history(OLDEST).requireSnapshotsSince(OLDEST)).doesNotThrowAnyException();
    }

    @Test
    void requireSnapshotsSince_afterTheOldestSnapshot_passes() {
        assertThatCode(() -> history(OLDEST).requireSnapshotsSince(OLDEST.plusSeconds(1)))
                .doesNotThrowAnyException();
    }

    @Test
    void requireSnapshotsSince_beforeTheOldestSnapshot_namesBothTimes() {
        assertThatThrownBy(() -> history(OLDEST).requireSnapshotsSince(OLDEST.minusSeconds(1)))
                .isInstanceOf(IncompleteSnapshotsException.class)
                .hasMessage("Raw snapshots are needed from 2025-12-31T23:59:59Z,"
                        + " but the oldest stored one is from 2026-01-01T00:00:00Z");
    }

    @Test
    void requireSnapshotsSince_withoutSnapshots_fails() {
        assertThatThrownBy(() -> history(null).requireSnapshotsSince(OLDEST))
                .isInstanceOf(IncompleteSnapshotsException.class)
                .hasMessage("Raw snapshots are needed from 2026-01-01T00:00:00Z, but none are stored");
    }

    private static SnapshotHistory history(@Nullable Instant oldest) {
        return new SnapshotHistory() {
            @Override
            public Optional<Instant> oldestFetchedAt() {
                return Optional.ofNullable(oldest);
            }

            @Override
            public void forEachClanSnapshot(
                    Tag clanTag, Instant from, Instant to, Consumer<ClanSnapshotStored> action) {}

            @Override
            public void forEachPlayerSnapshot(Instant from, Instant to, Consumer<PlayerSnapshotStored> action) {}

            @Override
            public void forEachCurrentWarSnapshot(
                    Instant from, Instant to, Consumer<CurrentWarSnapshotStored> action) {}

            @Override
            public void forEachLeagueGroupSnapshot(
                    Instant from, Instant to, Consumer<LeagueGroupSnapshotStored> action) {}

            @Override
            public void forEachCapitalRaidsSnapshot(
                    Tag clanTag, Instant from, Instant to, Consumer<CapitalRaidsSnapshotStored> action) {}

            @Override
            public void forEachLeagueWarSnapshot(Instant from, Instant to, Consumer<LeagueWarSnapshotStored> action) {}
        };
    }
}
