package app.clanstats.collector;

import app.clanstats.coc.Tag;
import java.time.Instant;

/**
 * A response with a clan's Clan War League group was stored. Published in the transaction that
 * stored the snapshot.
 *
 * @param snapshotId id of the row in {@code api_snapshots}
 * @param payload the response body (JSON)
 */
public record LeagueGroupSnapshotStored(long snapshotId, Tag clanTag, Instant fetchedAt, String payload) {

    @Override
    public String toString() {
        return "LeagueGroupSnapshotStored[snapshotId=" + snapshotId + ", clanTag=" + clanTag + ", fetchedAt="
                + fetchedAt + "]";
    }
}
