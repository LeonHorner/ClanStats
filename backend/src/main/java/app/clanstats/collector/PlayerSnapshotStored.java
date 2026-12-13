package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;

/**
 * A player response with its achievements was stored. Published in the transaction that stored the snapshot.
 *
 * @param snapshotId id of the row in {@code api_snapshots}
 * @param payload the response body (JSON)
 */
public record PlayerSnapshotStored(long snapshotId, Tag playerTag, Instant fetchedAt, String payload) {

    @Override
    public String toString() {
        return "PlayerSnapshotStored[snapshotId=" + snapshotId + ", playerTag=" + playerTag + ", fetchedAt=" + fetchedAt
                + "]";
    }
}
