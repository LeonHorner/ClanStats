/**
 * Tracked clans, clans, players and their memberships.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Clans",
        allowedDependencies = {"coc", "collector", "jooq"})
@NullMarked
package app.clanstats.clans;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
