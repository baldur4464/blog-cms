package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.config.I18nProperties;
import de.patrick.schmidt.blogcms.config.MenuProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import de.patrick.schmidt.blogcms.link.LinkTarget;
import de.patrick.schmidt.blogcms.link.LinkType;
import de.patrick.schmidt.blogcms.menu.dto.MenuItemDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class MenuTreeValidatorTest {

    private final MenuProperties properties = new MenuProperties();
    private final MenuTreeValidator validator = new MenuTreeValidator(properties, new LocaleService(new I18nProperties()));

    private static MenuItemDto item(Map<String, String> labels, LinkTarget target, MenuItemDto... children) {
        return new MenuItemDto(null, labels, target, false, List.of(children));
    }

    private static LinkTarget link(LinkType type) {
        return new LinkTarget(type, null, null, null, null);
    }

    @Test
    void validTwoLevelTreeIsNormalized() {
        UUID group = UUID.randomUUID();
        FieldViolations v = new FieldViolations();
        List<MenuItemDto> result = validator.validate(List.of(
                item(Map.of("de", "Leistungen", "en", " "), link(LinkType.NONE),
                        item(Map.of(), new LinkTarget(LinkType.PAGE, group, UUID.randomUUID(), "x", "beratung"))),
                item(Map.of("de", "Blog"), link(LinkType.BLOG))
        ), v, new ContentReferences());

        assertThat(v.list()).isEmpty();
        // leere Labels entfernt, fremde Link-Felder verworfen
        assertThat(result.getFirst().labels()).containsOnlyKeys("de");
        assertThat(result.getFirst().children().getFirst().target())
                .isEqualTo(new LinkTarget(LinkType.PAGE, group, null, null, "beratung"));
    }

    @Test
    void depthIsLimited() {
        FieldViolations v = new FieldViolations();
        validator.validate(List.of(
                item(Map.of("de", "A"), link(LinkType.NONE),
                        item(Map.of("de", "B"), link(LinkType.NONE),
                                item(Map.of("de", "C"), link(LinkType.BLOG))))
        ), v, new ContentReferences());

        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(tuple("items[0].children[0].children", "MAX_DEPTH"));
    }

    @Test
    void urlAndNoneNeedDefaultLabelAnchorTypeIsNotAllowed() {
        FieldViolations v = new FieldViolations();
        validator.validate(List.of(
                item(Map.of("en", "Docs"), new LinkTarget(LinkType.URL, null, null, "https://example.org", null)),
                item(Map.of("de", "Oben"), new LinkTarget(LinkType.ANCHOR, null, null, null, "top")),
                item(Map.of("xx", "?"), link(LinkType.BLOG))
        ), v, new ContentReferences());

        assertThat(v.list())
                .extracting(ValidationException.Violation::field, ValidationException.Violation::code)
                .containsExactly(
                        tuple("items[0].labels.de", "NOT_BLANK"),
                        tuple("items[1].target.type", "ENUM_INVALID"),
                        tuple("items[2].labels.xx", "ENUM_INVALID"));
    }

    @Test
    void missingTargetAndTooManyItems() {
        FieldViolations v = new FieldViolations();
        validator.validate(List.of(item(Map.of("de", "x"), null)), v, new ContentReferences());
        assertThat(v.list()).extracting(ValidationException.Violation::field).containsExactly("items[0].target");

        properties.setMaxItems(1);
        FieldViolations v2 = new FieldViolations();
        validator.validate(List.of(item(Map.of("de", "a"), link(LinkType.BLOG)), item(Map.of("de", "b"), link(LinkType.BLOG))),
                v2, new ContentReferences());
        assertThat(v2.list()).extracting(ValidationException.Violation::field).containsExactly("items");
    }
}
