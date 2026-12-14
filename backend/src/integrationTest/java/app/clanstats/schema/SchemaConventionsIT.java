package app.clanstats.schema;

import static org.assertj.core.api.Assertions.assertThat;

import app.clanstats.IntegrationTestConfiguration;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jooq.test.autoconfigure.JooqTest;
import org.springframework.context.annotation.Import;

/** Checks the conventions of the db-migration skill against the migrated schema. */
@JooqTest
@Import(IntegrationTestConfiguration.class)
class SchemaConventionsIT {

    @Autowired
    private DSLContext dsl;

    @Test
    void everyForeignKey_hasAnIndexStartingWithItsColumns() {
        var unindexed = dsl.fetch("""
                        select c.conname
                        from pg_constraint c
                        where c.contype = 'f'
                          and c.connamespace = 'public'::regnamespace
                          and not exists (
                            select 1 from pg_index i
                            where i.indrelid = c.conrelid
                              and (i.indkey::int2[])[0:cardinality(c.conkey) - 1] = c.conkey)
                        """).getValues(0, String.class);

        assertThat(unindexed).isEmpty();
    }

    @Test
    void constraints_areNamedWithTheirTypePrefix() {
        var misnamed = dsl.fetch("""
                        select conrelid::regclass || '.' || conname
                        from pg_constraint
                        where connamespace = 'public'::regnamespace
                          and conrelid <> 'flyway_schema_history'::regclass
                          and conrelid not in (select inhrelid from pg_inherits)
                          and not (contype = 'p' and conname like 'pk\\_%'
                                or contype = 'f' and conname like 'fk\\_%'
                                or contype = 'u' and conname like 'uq\\_%'
                                or contype = 'c' and conname like 'ck\\_%'
                                or contype = 'x' and conname like 'ex\\_%'
                                or contype = 'n')
                        """).getValues(0, String.class);

        assertThat(misnamed).isEmpty();
    }

    @Test
    void indexes_areNamedAfterTheirConstraintOrWithIndexOrUniquePrefix() {
        var misnamed = dsl.fetch("""
                        select i.indexrelid::regclass::text
                        from pg_index i
                        join pg_class t on t.oid = i.indrelid
                        where t.relnamespace = 'public'::regnamespace
                          and t.relname <> 'flyway_schema_history'
                          and t.oid not in (select inhrelid from pg_inherits)
                          and not exists (select 1 from pg_constraint c where c.conindid = i.indexrelid)
                          and i.indexrelid::regclass::text not like (case when i.indisunique then 'uq\\_%' else 'ix\\_%' end)
                        """).getValues(0, String.class);

        assertThat(misnamed).isEmpty();
    }
}
