/**
 * The public HTTP API under /api/v1.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "API",
        allowedDependencies = {"clans", "clangames", "coc", "donations", "families", "raids", "wars"})
@NullMarked
package app.clanstats.api;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
