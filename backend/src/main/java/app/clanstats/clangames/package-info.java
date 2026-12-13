/**
 * Clan Games events and per-player season results.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Clan Games",
        allowedDependencies = {"clans", "coc", "collector", "jooq"})
@NullMarked
package app.clanstats.clangames;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
