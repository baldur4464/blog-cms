package de.patrick.schmidt.blogcms.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    private static final UUID ID = UUID.fromString("a1b2c3d4-0000-0000-0000-000000000000");

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Spring Boot für Anfänger!   | spring-boot-fuer-anfaenger",
            "C# vs. Java                 | c-vs-java",
            "'   Hallo   Welt   '        | hallo-welt",
            "Straße & Größe              | strasse-groesse",
            "Café Niño                   | cafe-nino",
            "TITLE IN CAPS               | title-in-caps"
    })
    void normalizesAccordingToAdr011(String input, String expected) {
        assertThat(SlugUtils.toSlug(input)).isEqualTo(expected);
    }

    @Test
    void fallsBackToPrefixAndIdFragmentWhenNothingUsableRemains() {
        assertThat(SlugUtils.toSlugOrFallback("🚀🚀🚀", "post", ID, 280)).isEqualTo("post-a1b2c3d4");
        assertThat(SlugUtils.toSlugOrFallback("!!!", "tag", ID, 100)).isEqualTo("tag-a1b2c3d4");
    }

    @Test
    void truncatesToColumnLengthLeavingRoomForSuffix() {
        String longTitle = "ä".repeat(100); // wird zu 200 Zeichen "aeae…"
        String slug = SlugUtils.toSlugOrFallback(longTitle, "category", ID, 120);
        assertThat(slug).hasSizeLessThanOrEqualTo(110);
        assertThat(slug + "-99").hasSizeLessThanOrEqualTo(120);
    }

    @Test
    void truncationDoesNotLeaveTrailingHyphen() {
        String input = "a".repeat(89) + " b";  // Schnitt bei 90 landet genau auf dem Bindestrich
        assertThat(SlugUtils.toSlugOrFallback(input, "tag", ID, 100)).doesNotEndWith("-");
    }

    @Test
    void explicitSlugIsNormalizedButNeverFallsBack() {
        assertThat(SlugUtils.normalizeExplicit("Mein Eigener Slug", 280)).isEqualTo("mein-eigener-slug");
        assertThat(SlugUtils.normalizeExplicit("🚀", 280)).isEmpty();
    }
}
