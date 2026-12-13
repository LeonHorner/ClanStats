/**
 * Job queue, scheduling, the Clash of Clans API client and raw snapshots.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Collector",
        allowedDependencies = {"coc", "jooq"})
@NullMarked
package app.clanstats.collector;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
