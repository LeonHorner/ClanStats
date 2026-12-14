/**
 * Clan families: tracked clans grouped per installation, for example a main and a feeder clan, with
 * combined statistics over time.
 *
 * <p>Types in this package form the module's public interface; subpackages are internal.
 */
@ApplicationModule(
        displayName = "Clan families",
        allowedDependencies = {"clangames", "clans", "coc", "wars"})
@NullMarked
package app.clanstats.families;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
