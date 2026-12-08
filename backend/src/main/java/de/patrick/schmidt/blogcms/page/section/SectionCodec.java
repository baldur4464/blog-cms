package de.patrick.schmidt.blogcms.page.section;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/** (De-)Serialisierung der Sektionsliste für die JSONB-Spalte {@code pages.sections}. */
@Component
@RequiredArgsConstructor
public class SectionCodec {

    private static final TypeReference<List<PageSection>> LIST_TYPE = new TypeReference<>() {};

    private final JsonMapper jsonMapper;

    public List<PageSection> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return jsonMapper.readValue(json, LIST_TYPE);
    }

    public String write(List<PageSection> sections) {
        return jsonMapper.writeValueAsString(sections == null ? List.of() : sections);
    }
}
