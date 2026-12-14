package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;

/**
 * A response with a Clan War League war was stored. Published in the transaction that stored the
 * snapshot.
 *
 * @param snapshotId id of the row in {@code api_snapshots}
 * @param warTag the war tag from the league group
 * @param payload the response body (JSON)
 */
public record LeagueWarSnapshotStored(long snapshotId, Tag warTag, Instant fetchedAt, String payload) {

    @Override
    public String toString() {
        return "LeagueWarSnapshotStored[snapshotId=" + snapshotId + ", warTag=" + warTag + ", fetchedAt=" + fetchedAt
                + "]";
    }
}
