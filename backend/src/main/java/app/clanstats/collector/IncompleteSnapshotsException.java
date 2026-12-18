package app.clanstats.collector;

import java.time.Instant;
import java.util.Optional;

/**
 * A recompute was refused because the stored raw snapshots do not reach back far enough: deleting the
 * derived statistics would lose what cannot be derived again.
 */
public class IncompleteSnapshotsException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    IncompleteSnapshotsException(Instant needed, Optional<Instant> oldest) {
        super("Raw snapshots are needed from " + needed + ", but "
                + oldest.map(at -> "the oldest stored one is from " + at).orElse("none are stored"));
    }
}
