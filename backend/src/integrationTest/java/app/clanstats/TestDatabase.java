package app.clanstats;

import org.jooq.DSLContext;

/** Resets shared data between integration tests, which share one database. */
public final class TestDatabase {

    private TestDatabase() {}

    /**
     * Deletes all clans and players together with everything that references them (memberships,
     * results, observations, wars, donations), whichever module stored it.
     */
    public static void deleteClansAndPlayers(DSLContext dsl) {
        dsl.execute("TRUNCATE clans, players CASCADE");
    }
}
