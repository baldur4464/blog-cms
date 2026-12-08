package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.system.CmsVersion;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class ThemeManifestValidatorTest {

    private static final String VALID = """
            {
              "id": "default", "name": "Default", "version": "1.0.0",
              "author": { "name": "blog-cms", "url": "https://example.com" },
              "requires": { "api": "v1", "cms": ">=2.0.0" },
              "menuLocations": [ { "key": "header", "label": { "de": "Kopfzeile" } }, { "key": "footer" } ],
              "sectionTypes": ["hero", "text"],
              "routes": { "home": "/{locale}/", "post": "/{locale}/blog/{slug}" },
              "somethingNew": true
            }
            """;

    private final ThemeManifestValidator validator = new ThemeManifestValidator(new CmsVersion("2.1.0"));

    private static ObjectNode json(String s) {
        return (ObjectNode) ThemeManifestValidator.parse(s.getBytes(StandardCharsets.UTF_8)).orElseThrow();
    }

    @Test
    void acceptsValidManifestAndIgnoresUnknownFields() {
        FieldViolations v = new FieldViolations();
        ThemeManifest manifest = validator.validate(json(VALID), v);

        assertThat(v.list()).isEmpty();
        assertThat(manifest.id()).isEqualTo("default");
        assertThat(manifest.menuLocationKeys()).containsExactly("header", "footer");
        assertThat(manifest.author().url()).isEqualTo("https://example.com");
    }

    @Test
    void reportsAllInvalidFields() {
        ObjectNode root = json(VALID);
        root.put("id", "Default Theme");
        root.put("version", "1.0");
        root.putArray("sectionTypes").add("hero").add("carousel");
        root.putObject("routes").put("page", "/{locale}/x").put("archive", "/a");
        ((ObjectNode) root.get("menuLocations").get(1)).put("key", "header");

        FieldViolations v = new FieldViolations();
        assertThat(validator.validate(root, v)).isNull();
        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::messageKey)
                .containsExactlyInAnyOrder(
                        tuple("manifest.id", "error.theme.manifest.id"),
                        tuple("manifest.version", "error.theme.manifest.version"),
                        tuple("manifest.menuLocations[1].key", "error.theme.manifest.duplicate"),
                        tuple("manifest.sectionTypes[1]", "error.theme.manifest.sectionTypeUnknown"),
                        tuple("manifest.routes.page", "error.theme.manifest.routeSlug"),
                        tuple("manifest.routes.archive", "error.theme.manifest.routeUnknown"));
    }

    @Test
    void rejectsRoutePatternsTheResolverCannotUse() {
        ObjectNode root = json(VALID);
        root.putObject("routes")
                .put("home", "/{locale}/{slug}")
                .put("post", "/{locale}/blog/{id}/{slug}")
                .put("category", "/{locale}/{slug}/{slug}");

        FieldViolations v = new FieldViolations();
        assertThat(validator.validate(root, v)).isNull();
        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::messageKey)
                .containsExactlyInAnyOrder(
                        tuple("manifest.routes.home", "error.theme.manifest.routePattern"),
                        tuple("manifest.routes.post", "error.theme.manifest.routePattern"),
                        tuple("manifest.routes.category", "error.theme.manifest.routePattern"));
    }

    @Test
    void incompatibleRequirementsUseThemeIncompatibleCode() {
        ObjectNode root = json(VALID);
        ((ObjectNode) root.get("requires")).put("api", "v2").put("cms", ">=3.0.0");

        FieldViolations v = new FieldViolations();
        validator.validate(root, v);
        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactlyInAnyOrder(
                        tuple("manifest.requires.api", ThemeManifestValidator.INCOMPATIBLE),
                        tuple("manifest.requires.cms", ThemeManifestValidator.INCOMPATIBLE));
    }

    @Test
    void cmsRequirementIsSkippedWhenVersionUnknown() {
        ObjectNode root = json(VALID);
        ((ObjectNode) root.get("requires")).put("cms", ">=99.0.0");

        FieldViolations v = new FieldViolations();
        new ThemeManifestValidator(new CmsVersion(null)).validate(root, v);
        assertThat(v.list()).isEmpty();
    }

    @Test
    void wrongTypesAreFieldErrorsNotExceptions() {
        JsonNode root = json("""
                { "id": 5, "name": "", "version": "1.0.0", "requires": "v1", "menuLocations": {}, "sectionTypes": "hero" }
                """);
        FieldViolations v = new FieldViolations();
        assertThat(validator.validate(root, v)).isNull();
        assertThat(v.list()).extracting(ValidationException.Violation::field)
                .contains("manifest.id", "manifest.name", "manifest.requires.api", "manifest.menuLocations", "manifest.sectionTypes");
    }
}
