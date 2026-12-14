/**
 * Raid Weekends of the Clan Capital: who attacked, how much capital gold each member looted and how
 * many attacks were left unused.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Raid Weekends",
        allowedDependencies = {"clans", "coc", "collector", "jooq"})
@NullMarked
package app.clanstats.raids;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
