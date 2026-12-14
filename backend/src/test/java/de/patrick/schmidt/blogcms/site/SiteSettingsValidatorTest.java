package de.patrick.schmidt.blogcms.site;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.config.I18nProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class SiteSettingsValidatorTest {

    private final SiteSettingsValidator validator = new SiteSettingsValidator(new LocaleService(new I18nProperties()));

    @Test
    void titleIsTrimmedAndEmptyTranslationsAreRemoved() {
        FieldViolations v = new FieldViolations();
        Map<String, String> result = validator.title(Map.of("de", "  Mein Blog ", "en", " "), v);

        assertThat(v.list()).isEmpty();
        assertThat(result).containsExactly(Map.entry("de", "Mein Blog"));
    }

    @Test
    void titleInDefaultLocaleIsRequired() {
        FieldViolations v = new FieldViolations();
        validator.title(Map.of("en", "My Blog"), v);

        assertThat(v.list())
                .extracting(x -> x.field(), x -> x.code())
                .containsExactly(tuple("title.de", FieldViolations.NOT_BLANK));
    }

    @Test
    void missingTitleMapIsReportedAsMissingDefault() {
        FieldViolations v = new FieldViolations();
        validator.title(null, v);

        assertThat(v.list()).extracting(x -> x.field()).containsExactly("title.de");
    }

    @Test
    void unsupportedLocalesAndTooLongValuesAreRejected() {
        Map<String, String> raw = new HashMap<>();
        raw.put("de", "x".repeat(SiteSettingsValidator.TAGLINE_MAX_LENGTH + 1));
        raw.put("fr", "Bonjour");
        FieldViolations v = new FieldViolations();
        Map<String, String> result = validator.tagline(raw, v);

        assertThat(result).isEmpty();
        assertThat(v.list())
                .extracting(x -> x.field(), x -> x.code())
                .containsExactlyInAnyOrder(
                        tuple("tagline.de", FieldViolations.SIZE),
                        tuple("tagline.fr", FieldViolations.ENUM_INVALID));
    }

    @Test
    void taglineIsOptionalAndLocaleTagsAreNormalized() {
        FieldViolations v = new FieldViolations();
        Map<String, String> result = validator.tagline(Map.of("EN", "Notes"), v);

        assertThat(v.list()).isEmpty();
        assertThat(result).containsExactly(Map.entry("en", "Notes"));
    }
}
