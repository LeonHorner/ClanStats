/**
 * Clash of Clans domain primitives shared by all modules: player and clan tags, API timestamps and
 * war states. Depends on no other module.
 */
@ApplicationModule(
        displayName = "Clash of Clans primitives",
        allowedDependencies = {})
@NullMarked
package app.clanstats.coc;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
