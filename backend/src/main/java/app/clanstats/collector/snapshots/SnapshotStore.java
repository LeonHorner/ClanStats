package app.clanstats.collector.snapshots;

import static app.clanstats.jooq.Tables.API_SNAPSHOTS;

import app.clanstats.coc.Tag;
import app.clanstats.collector.cocapi.ApiResponse;
import java.time.Instant;
import java.time.ZoneOffset;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Stores raw API responses in {@code api_snapshots}: successful responses with their body, and
 * responses that report the resource as missing or private with their status only. Responses about
 * the API itself (throttling, maintenance, errors) describe no resource and are not stored.
 */
@Component
public class SnapshotStore {

    private final DSLContext dsl;

    SnapshotStore(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Stores a response and returns the snapshot id.
     *
     * @throws IllegalArgumentException for responses that describe no resource
     */
    public long store(String resource, Tag tag, ApiResponse response) {
        return switch (response) {
            case ApiResponse.Success success ->
                insert(resource, tag, success.status(), success.fetchedAt(), JSONB.valueOf(success.body()));
            case ApiResponse.NotFound notFound -> insert(resource, tag, 404, notFound.fetchedAt(), null);
            case ApiResponse.AccessDenied denied -> insert(resource, tag, 403, denied.fetchedAt(), null);
            default -> throw new IllegalArgumentException("Not a resource response: " + response);
        };
    }

    private long insert(String resource, Tag tag, int status, Instant fetchedAt, @Nullable JSONB payload) {
        return dsl.insertInto(API_SNAPSHOTS)
                .set(API_SNAPSHOTS.RESOURCE, resource)
                .set(API_SNAPSHOTS.RESOURCE_TAG, tag.value())
                .set(API_SNAPSHOTS.STATUS_CODE, status)
                .set(API_SNAPSHOTS.FETCHED_AT, fetchedAt.atOffset(ZoneOffset.UTC))
                .set(API_SNAPSHOTS.PAYLOAD, payload)
                .returning(API_SNAPSHOTS.ID)
                .fetchSingle()
                .getId();
    }
}
