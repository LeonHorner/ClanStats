package app.clanstats.clans.internal;

import static app.clanstats.jooq.Tables.TRACKED_CLANS;

import app.clanstats.clans.internal.TrackedClanSync.Status;
import app.clanstats.clans.internal.TrackedClanSync.TrackedClan;
import app.clanstats.coc.Tag;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** Stores the tracked clans. */
@Component
class TrackedClanRepository {

    private final DSLContext dsl;

    TrackedClanRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    List<TrackedClan> findAll() {
        return dsl.select(TRACKED_CLANS.CLAN_TAG, TRACKED_CLANS.STATUS)
                .from(TRACKED_CLANS)
                .fetch(row -> new TrackedClan(
                        new Tag(row.value1()), Status.valueOf(row.value2().toUpperCase(Locale.ROOT))));
    }

    List<Tag> activeTags() {
        return dsl.select(TRACKED_CLANS.CLAN_TAG)
                .from(TRACKED_CLANS)
                .where(TRACKED_CLANS.STATUS.eq("active"))
                .orderBy(TRACKED_CLANS.PRIORITY.desc(), TRACKED_CLANS.ADDED_AT)
                .fetch(row -> new Tag(row.value1()));
    }

    void add(Collection<Tag> tags, Instant now) {
        for (Tag tag : tags) {
            dsl.insertInto(TRACKED_CLANS)
                    .set(TRACKED_CLANS.CLAN_TAG, tag.value())
                    .set(TRACKED_CLANS.STATUS, "active")
                    .set(TRACKED_CLANS.ADDED_AT, now.atOffset(ZoneOffset.UTC))
                    .execute();
        }
    }

    void setStatus(Collection<Tag> tags, Status status) {
        if (tags.isEmpty()) {
            return;
        }
        dsl.update(TRACKED_CLANS)
                .set(TRACKED_CLANS.STATUS, status.name().toLowerCase(Locale.ROOT))
                .where(TRACKED_CLANS.CLAN_TAG.in(tags.stream().map(Tag::value).toList()))
                .execute();
    }
}
