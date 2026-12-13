package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;

/**
 * A clan response with its member list was stored. Published in the transaction that stored the snapshot.
 *
 * @param snapshotId id of the row in {@code api_snapshots}
 * @param payload the response body (JSON)
 */
public record ClanSnapshotStored(long snapshotId, Tag clanTag, Instant fetchedAt, String payload) {

    @Override
    public String toString() {
        return "ClanSnapshotStored[snapshotId=" + snapshotId + ", clanTag=" + clanTag + ", fetchedAt=" + fetchedAt
                + "]";
    }
}
