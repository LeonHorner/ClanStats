package app.clanstats.collector.exclusions;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;
import static app.clanstats.jooq.Tables.COLLECTOR_JOBS;
import static app.clanstats.jooq.Tables.EXCLUDED_PLAYERS;

import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Component;

/** The excluded players and the deletion of their raw data and jobs. */
@Component
class ExclusionRepository {

    /** A stored response, identified as the partitioned table requires. */
    record SnapshotKey(long id, OffsetDateTime fetchedAt) {}

    private final DSLContext dsl;

    ExclusionRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    Set<Tag> tags() {
        return dsl
                .select(EXCLUDED_PLAYERS.PLAYER_TAG)
                .from(EXCLUDED_PLAYERS)
                .fetch(EXCLUDED_PLAYERS.PLAYER_TAG)
                .stream()
                .map(Tag::new)
                .collect(Collectors.toUnmodifiableSet());
    }

    void add(Tag tag, Instant excludedAt) {
        dsl.insertInto(EXCLUDED_PLAYERS)
                .set(EXCLUDED_PLAYERS.PLAYER_TAG, tag.value())
                .set(EXCLUDED_PLAYERS.EXCLUDED_AT, excludedAt.atOffset(ZoneOffset.UTC))
                .onConflictDoNothing()
                .execute();
    }

    void remove(Collection<Tag> tags) {
        dsl.deleteFrom(EXCLUDED_PLAYERS)
                .where(EXCLUDED_PLAYERS.PLAYER_TAG.in(
                        tags.stream().map(Tag::value).toList()))
                .execute();
    }

    /** Deletes the player's own responses and their collection job. */
    void deletePlayerResponsesAndJob(Tag tag) {
        dsl.deleteFrom(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.RESOURCE.eq("player"))
                .and(API_SNAPSHOTS.RESOURCE_TAG.eq(tag.value()))
                .execute();
        dsl.deleteFrom(COLLECTOR_JOBS)
                .where(COLLECTOR_JOBS.TYPE.eq("player"))
                .and(COLLECTOR_JOBS.TARGET.eq(tag.value()))
                .execute();
    }

    /** Responses whose body contains the tag as a string anywhere. */
    List<SnapshotKey> responsesMentioning(Tag tag) {
        return dsl.select(API_SNAPSHOTS.ID, API_SNAPSHOTS.FETCHED_AT)
                .from(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.PAYLOAD.isNotNull())
                .and(API_SNAPSHOTS.PAYLOAD.cast(SQLDataType.CLOB).contains("\"" + tag.value() + "\""))
                .fetch(row -> new SnapshotKey(row.value1(), row.value2()));
    }

    Optional<String> payload(SnapshotKey key) {
        return dsl.select(API_SNAPSHOTS.PAYLOAD)
                .from(API_SNAPSHOTS)
                .where(API_SNAPSHOTS.ID.eq(key.id()))
                .and(API_SNAPSHOTS.FETCHED_AT.eq(key.fetchedAt()))
                .fetchOptional(API_SNAPSHOTS.PAYLOAD)
                .filter(Objects::nonNull)
                .map(JSONB::data);
    }

    void replacePayload(SnapshotKey key, String payload) {
        dsl.update(API_SNAPSHOTS)
                .set(API_SNAPSHOTS.PAYLOAD, JSONB.valueOf(payload))
                .where(API_SNAPSHOTS.ID.eq(key.id()))
                .and(API_SNAPSHOTS.FETCHED_AT.eq(key.fetchedAt()))
                .execute();
    }
}
