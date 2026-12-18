package de.patrick.schmidt.blogcms.page.section;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static de.patrick.schmidt.blogcms.page.section.FieldSpec.*;

/**
 * Registry der Sektionstypen V1 (ADR-020 Kapitel 4). Ein neuer Typ = ein neuer Eintrag;
 * kompatible Erweiterungen (neue optionale Felder) brauchen keine Migration.
 */
public enum SectionType {

    HERO("hero",
            text("title", 200).asRequired(),
            text("subtitle", 500),
            media("imageMediaId"),
            object("cta",
                    text("label", 80).asRequired(),
                    link("link").asRequired())),

    TEXT("text",
            text("title", 200),
            markdown("markdown").asRequired()),

    IMAGE_TEXT("image_text",
            text("title", 200),
            markdown("markdown").asRequired(),
            media("imageMediaId").asRequired(),
            enumOf("imagePosition", "LEFT", "RIGHT").asRequired()),

    FEATURES("features",
            text("title", 200),
            list("items", 1, 12,
                    text("title", 200).asRequired(),
                    markdown("markdown"),
                    media("imageMediaId")).asRequired()),

    CTA("cta",
            text("title", 200).asRequired(),
            markdown("markdown"),
            object("button",
                    text("label", 80).asRequired(),
                    link("link").asRequired()).asRequired()),

    GALLERY("gallery",
            text("title", 200),
            mediaList("imageMediaIds", 1, 30).asRequired()),

    POST_LIST("post_list",
            text("title", 200),
            integer("limit", 1, 12).asRequired(),
            category("categoryId"));

    private final String key;
    private final List<FieldSpec> fields;

    SectionType(String key, FieldSpec... fields) {
        this.key = key;
        this.fields = List.of(fields);
    }

    public String key() {
        return key;
    }

    public List<FieldSpec> fields() {
        return fields;
    }

    public static Optional<SectionType> fromKey(String key) {
        return Arrays.stream(values()).filter(t -> t.key.equals(key)).findFirst();
    }

    public static List<String> keys() {
        return Arrays.stream(values()).map(SectionType::key).toList();
    }
}
