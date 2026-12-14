package app.clanstats;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Verifies the module boundaries: no access to another module's internal packages, no undeclared
 * dependencies and no cycles between modules.
 */
class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(ClanStatsApplication.class);

    @Test
    void modules_respectTheirBoundaries() {
        modules.verify();
    }

    @Test
    void modules_matchTheArchitecture() {
        assertThat(modules.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
                .containsExactlyInAnyOrder(
                        "api",
                        "clangames",
                        "clans",
                        "coc",
                        "collector",
                        "donations",
                        "families",
                        "jooq",
                        "raids",
                        "wars");
    }
}
