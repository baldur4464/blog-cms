package de.patrick.schmidt.blogcms.page.section;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.config.PageProperties;
import de.patrick.schmidt.blogcms.content.HtmlContentSanitizer;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class SectionValidatorTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final PageProperties properties = new PageProperties();
    private final SectionValidator validator = new SectionValidator(properties, new HtmlContentSanitizer());

    private static PageSection section(String type, String anchor, String json) {
        JsonNode data = JSON.readTree(json);
        return new PageSection(null, type, anchor, data);
    }

    private List<ValidationException.Violation> validate(PageSection... sections) {
        FieldViolations v = new FieldViolations();
        validator.validate(List.of(sections), v, new ContentReferences());
        return v.list();
    }

    @Test
    void validSectionsPassAndGetIds() {
        FieldViolations v = new FieldViolations();
        List<PageSection> result = validator.validate(List.of(
                section("hero", "start", """
                        {"title": "Willkommen", "cta": {"label": "Mehr", "link": {"type": "ANCHOR", "anchor": "about"}}}"""),
                section("text", "about", """
                        {"title": "Über uns", "html": "<p>Hallo</p>"}"""),
                section("features", null, """
                        {"items": [{"title": "Schnell"}, {"title": "Sicher", "html": "…"}]}"""),
                section("post_list", null, """
                        {"limit": 3}""")
        ), v, new ContentReferences());

        assertThat(v.list()).isEmpty();
        assertThat(result).hasSize(4).allSatisfy(s -> assertThat(s.id()).isNotNull());
    }

    @Test
    void unknownTypeIsEnumInvalid() {
        assertThat(validate(section("carousel", null, "{}")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(tuple("sections[0].type", "ENUM_INVALID"));
    }

    @Test
    void missingRequiredAndUnknownFieldsAreReportedWithPath() {
        assertThat(validate(section("cta", null, """
                {"title": "", "foo": 1, "button": {"label": "Los"}}""")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactlyInAnyOrder(
                        tuple("sections[0].data.foo", "UNKNOWN_FIELD"),
                        tuple("sections[0].data.title", "NOT_BLANK"),
                        tuple("sections[0].data.button.link", "NOT_NULL"));
    }

    @Test
    void listBoundsAndNestedItemErrors() {
        assertThat(validate(section("features", null, """
                {"items": []}""")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(tuple("sections[0].data.items", "SIZE"));

        assertThat(validate(section("features", null, """
                {"items": [{"title": "ok"}, {"html": "kein Titel"}]}""")))
                .extracting(ValidationException.Violation::field)
                .containsExactly("sections[0].data.items[1].title");
    }

    @Test
    void enumIntegerAndTypeChecks() {
        assertThat(validate(section("image_text", null, """
                {"html": "x", "imageMediaId": "not-a-uuid", "imagePosition": "TOP"}""")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactlyInAnyOrder(
                        tuple("sections[0].data.imageMediaId", "PATTERN"),
                        tuple("sections[0].data.imagePosition", "ENUM_INVALID"));

        assertThat(validate(section("post_list", null, """
                {"limit": 99}""")))
                .extracting(ValidationException.Violation::code).containsExactly("SIZE");

        assertThat(validate(section("text", null, """
                {"html": 42}""")))
                .extracting(ValidationException.Violation::code).containsExactly("TYPE_MISMATCH");
    }

    @Test
    void anchorsMustBeValidAndUnique() {
        assertThat(validate(
                section("text", "about", "{\"html\": \"a\"}"),
                section("text", "about", "{\"html\": \"b\"}"),
                section("text", "Not Valid", "{\"html\": \"c\"}")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(
                        tuple("sections[1].anchor", "DUPLICATE"),
                        tuple("sections[2].anchor", "PATTERN"));
    }

    @Test
    void anchorLinkMustPointToExistingAnchorOnSamePage() {
        assertThat(validate(section("cta", null, """
                {"title": "x", "button": {"label": "Los", "link": {"type": "ANCHOR", "anchor": "missing"}}}""")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(tuple("sections[0].data.button.link.anchor", "NOT_FOUND"));
    }

    @Test
    void linkValidationAndReferenceCollection() {
        UUID mediaId = UUID.randomUUID();
        UUID pageGroup = UUID.randomUUID();
        FieldViolations v = new FieldViolations();
        ContentReferences refs = new ContentReferences();
        validator.validate(List.of(
                section("hero", null, """
                        {"title": "x", "imageMediaId": "%s",
                         "cta": {"label": "Los", "link": {"type": "PAGE", "pageGroupId": "%s"}}}"""
                        .formatted(mediaId, pageGroup)),
                section("cta", null, """
                        {"title": "x", "button": {"label": "Los", "link": {"type": "URL", "url": "javascript:alert(1)"}}}"""),
                section("cta", null, """
                        {"title": "x", "button": {"label": "Los", "link": {"type": "NONE"}}}""")
        ), v, refs);

        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(
                        tuple("sections[1].data.button.link.url", "PATTERN"),
                        tuple("sections[2].data.button.link.type", "ENUM_INVALID"));
    }

    @Test
    void htmlIsSanitizedAlsoInNestedItems() {
        FieldViolations v = new FieldViolations();
        List<PageSection> result = validator.validate(List.of(section("features", null, """
                {"items": [{"title": "x", "html": "<p onclick='x()'>ok<script>alert(1)</script></p>"}]}""")),
                v, new ContentReferences());
        assertThat(v.list()).isEmpty();
        assertThat(result.getFirst().data().at("/items/0/html").stringValue()).isEqualTo("<p>ok</p>");
    }

    @Test
    void requiredHtmlWithoutContentIsBlank() {
        assertThat(validate(section("text", null, """
                {"html": "<p></p><script>alert(1)</script>"}""")))
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(tuple("sections[0].data.html", "NOT_BLANK"));
    }

    @Test
    void tooManySections() {
        properties.setMaxSections(2);
        List<PageSection> many = new ArrayList<>(Collections.nCopies(3, section("text", null, "{\"html\": \"x\"}")));
        FieldViolations v = new FieldViolations();
        validator.validate(many, v, new ContentReferences());
        assertThat(v.list()).extracting(ValidationException.Violation::field).containsExactly("sections");
    }
}
