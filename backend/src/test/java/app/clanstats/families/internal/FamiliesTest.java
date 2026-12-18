package app.clanstats.families.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.clanstats.coc.Tag;
import app.clanstats.families.FamilyQueries.FamilyView;
import app.clanstats.families.internal.FamiliesProperties.FamilyProperties;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FamiliesTest {

    private static FamilyProperties family(@Nullable String id, @Nullable String name, String... clans) {
        return new FamilyProperties(id, name, List.of(clans));
    }

    @Test
    void of_normalizesTheClanTagsAndKeepsTheOrder() {
        var families = Families.of(
                List.of(family("main-family", "Main Family", "2pq0ly", "#YYLQ2"), family("other", "Other", "#QQ0GG")));

        assertThat(families.all())
                .containsExactly(
                        new FamilyView("main-family", "Main Family", List.of(new Tag("#2PQ0LY"), new Tag("#YYLQ2"))),
                        new FamilyView("other", "Other", List.of(new Tag("#QQ0GG"))));
    }

    @Test
    void byId_findsTheFamily() {
        var families = Families.of(List.of(family("main", "Main", "#2PQ0LY")));

        assertThat(families.byId("main")).map(FamilyView::name).contains("Main");
        assertThat(families.byId("other")).isEmpty();
    }

    @Test
    void of_withoutFamilies_isEmpty() {
        assertThat(Families.of(List.of()).all()).isEmpty();
    }

    @Test
    void clanInTwoFamilies_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("a", "A", "#2PQ0LY"), family("b", "B", "2PQOLY"))))
                .withMessageContaining("Clan #2PQ0LY is in families 'a' and 'b'");
    }

    @Test
    void sameIdTwice_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("a", "A", "#2PQ0LY"), family("a", "B", "#YYLQ2"))))
                .withMessageContaining("Family id 'a' is used twice");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Main", "main family", "-main", "main-", "main--family", "", "a`", "a{", "a/", "a:", "a_b"})
    void idThatIsNotLowerCaseWithHyphens_isRejected(String id) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family(id, "Main", "#2PQ0LY"))))
                .withMessageContaining("must consist of lower-case letters, digits and hyphens");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "z", "0", "9", "main", "main-family-2", "a-z-0-9"})
    void lowerCaseIdWithSingleHyphens_isAccepted(String id) {
        assertThat(Families.of(List.of(family(id, "Main", "#2PQ0LY"))).all())
                .singleElement()
                .extracting(FamilyView::id)
                .isEqualTo(id);
    }

    @Test
    void missingId_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family(null, "Main", "#2PQ0LY"))))
                .withMessageContaining("Family id ''");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void blankName_isRejected(String name) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("main", name, "#2PQ0LY"))))
                .withMessageContaining("Family 'main' needs a name");
    }

    @Test
    void missingName_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("main", null, "#2PQ0LY"))))
                .withMessageContaining("Family 'main' needs a name");
    }

    @Test
    void familyWithoutClans_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("main", "Main"))))
                .withMessageContaining("Family 'main' needs at least one clan");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(new FamilyProperties("main", "Main", null))))
                .withMessageContaining("Family 'main' needs at least one clan");
    }

    @Test
    void invalidClanTag_isRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("main", "Main", "#ABC"))))
                .withMessageContaining("Family 'main' lists an invalid clan tag '#ABC'");
    }

    @Test
    void allProblems_areReportedTogether() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Families.of(List.of(family("Main", "", "#ABC"))))
                .withMessageContaining("lower-case")
                .withMessageContaining("needs a name")
                .withMessageContaining("invalid clan tag");
    }
}
