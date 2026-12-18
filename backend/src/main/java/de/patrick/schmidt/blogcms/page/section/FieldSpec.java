package de.patrick.schmidt.blogcms.page.section;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Beschreibung eines Feldes einer Sektion. Dient serverseitig der Validierung und
 * Auflösung und wird dem Admin-Frontend als Schema für generische Formulare ausgeliefert.
 *
 * @param min  Mindestlänge/-anzahl bzw. Minimalwert (je nach Art)
 * @param max  Maximallänge/-anzahl bzw. Maximalwert (je nach Art)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record FieldSpec(
        String name,
        FieldKind kind,
        boolean required,
        Integer min,
        Integer max,
        List<String> values,
        List<FieldSpec> fields
) {
    /** Obergrenze für Markdown-Felder. */
    public static final int MARKDOWN_MAX_LENGTH = 50_000;

    public static FieldSpec text(String name, int max) {
        return new FieldSpec(name, FieldKind.TEXT, false, null, max, List.of(), List.of());
    }

    public static FieldSpec markdown(String name) {
        return new FieldSpec(name, FieldKind.MARKDOWN, false, null, MARKDOWN_MAX_LENGTH, List.of(), List.of());
    }

    public static FieldSpec media(String name) {
        return new FieldSpec(name, FieldKind.MEDIA, false, null, null, List.of(), List.of());
    }

    public static FieldSpec mediaList(String name, int min, int max) {
        return new FieldSpec(name, FieldKind.MEDIA_LIST, false, min, max, List.of(), List.of());
    }

    public static FieldSpec link(String name) {
        return new FieldSpec(name, FieldKind.LINK, false, null, null, List.of(), List.of());
    }

    public static FieldSpec enumOf(String name, String... values) {
        return new FieldSpec(name, FieldKind.ENUM, false, null, null, List.of(values), List.of());
    }

    public static FieldSpec integer(String name, int min, int max) {
        return new FieldSpec(name, FieldKind.INTEGER, false, min, max, List.of(), List.of());
    }

    public static FieldSpec category(String name) {
        return new FieldSpec(name, FieldKind.CATEGORY, false, null, null, List.of(), List.of());
    }

    public static FieldSpec object(String name, FieldSpec... fields) {
        return new FieldSpec(name, FieldKind.OBJECT, false, null, null, List.of(), List.of(fields));
    }

    public static FieldSpec list(String name, int min, int max, FieldSpec... itemFields) {
        return new FieldSpec(name, FieldKind.LIST, false, min, max, List.of(), List.of(itemFields));
    }

    public FieldSpec asRequired() {
        return new FieldSpec(name, kind, true, min, max, values, fields);
    }
}
