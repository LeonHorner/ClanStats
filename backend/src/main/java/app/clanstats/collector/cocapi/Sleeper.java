package app.clanstats.collector.cocapi;

import java.time.Duration;

/** Waits for a duration. Replaced in tests so that they never sleep. */
@FunctionalInterface
interface Sleeper {

    void sleep(Duration duration) throws InterruptedException;
}
