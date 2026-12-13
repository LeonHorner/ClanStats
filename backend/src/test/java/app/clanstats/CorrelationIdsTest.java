package app.clanstats;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CorrelationIdsTest {

    private static final UUID GENERATED = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @ParameterizedTest
    @ValueSource(
            strings = {"a", "request-42", "A.b_c-9", "0123456789012345678901234567890123456789012345678901234567890123"
            })
    void resolve_withValidIncomingId_keepsIt(String incoming) {
        assertThat(CorrelationIds.resolve(incoming, CorrelationIdsTest::fixedUuid))
                .isEqualTo(incoming);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(
            strings = {
                "  ",
                "with space",
                "line\nbreak",
                "quote\"",
                "ümlaut",
                "01234567890123456789012345678901234567890123456789012345678901234"
            })
    void resolve_withMissingOrInvalidIncomingId_generatesANewOne(@Nullable String incoming) {
        assertThat(CorrelationIds.resolve(incoming, CorrelationIdsTest::fixedUuid))
                .isEqualTo(GENERATED.toString());
    }

    @Test
    void resolve_withoutIncomingId_usesADifferentIdForEachCall() {
        assertThat(CorrelationIds.resolve(null, UUID::randomUUID))
                .isNotEqualTo(CorrelationIds.resolve(null, UUID::randomUUID));
    }

    private static UUID fixedUuid() {
        return GENERATED;
    }
}
