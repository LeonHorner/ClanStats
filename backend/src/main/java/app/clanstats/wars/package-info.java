/**
 * Clan wars, their participants and attacks.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Wars",
        allowedDependencies = {"clans", "coc", "collector", "jooq"})
@NullMarked
package app.clanstats.wars;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
