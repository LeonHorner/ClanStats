/**
 * Troops donated and received per player over time, derived from the clan member lists.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Donations",
        allowedDependencies = {"clans", "coc", "collector", "jooq"})
@NullMarked
package app.clanstats.donations;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
