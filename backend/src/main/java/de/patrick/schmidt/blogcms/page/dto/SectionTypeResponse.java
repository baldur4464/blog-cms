package de.patrick.schmidt.blogcms.page.dto;

import de.patrick.schmidt.blogcms.page.section.FieldSpec;
import de.patrick.schmidt.blogcms.page.section.SectionType;

import java.util.List;

/** Schema eines Sektionstyps für generische Editor-Formulare. */
public record SectionTypeResponse(String type, List<FieldSpec> fields) {

    public static SectionTypeResponse from(SectionType type) {
        return new SectionTypeResponse(type.key(), type.fields());
    }
}
