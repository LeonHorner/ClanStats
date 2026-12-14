package app.clanstats;

import static app.clanstats.jooq.Tables.EVENT_PUBLICATION;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;

/** The generated jOOQ classes match the schema that the Flyway migrations create. */
@JooqTest
@Import(IntegrationTestConfiguration.class)
class JooqCodegenIT {

    @Autowired
    private DSLContext dsl;

    @Test
    void generatedTable_writesAndReadsRowsOfTheMigratedSchema() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000042");
        OffsetDateTime published = OffsetDateTime.of(2026, 12, 13, 12, 0, 0, 0, ZoneOffset.UTC);

        dsl.insertInto(EVENT_PUBLICATION)
                .set(EVENT_PUBLICATION.ID, id)
                .set(EVENT_PUBLICATION.LISTENER_ID, "listener")
                .set(EVENT_PUBLICATION.EVENT_TYPE, "example.Event")
                .set(EVENT_PUBLICATION.SERIALIZED_EVENT, "{}")
                .set(EVENT_PUBLICATION.PUBLICATION_DATE, published)
                .execute();

        var row = dsl.selectFrom(EVENT_PUBLICATION)
                .where(EVENT_PUBLICATION.ID.eq(id))
                .fetchSingle();
        assertThat(row.getPublicationDate()).isEqualTo(published);
        assertThat(row.getCompletionDate()).isNull();
    }
}
