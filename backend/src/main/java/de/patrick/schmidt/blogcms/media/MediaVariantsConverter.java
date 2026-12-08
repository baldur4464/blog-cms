package de.patrick.schmidt.blogcms.media;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/** JSONB-Spalte {@code media.variants} ⇄ Map Größenname → {@link MediaVariant}. */
@Converter
public class MediaVariantsConverter implements AttributeConverter<Map<String, MediaVariant>, String> {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<LinkedHashMap<String, MediaVariant>> TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(Map<String, MediaVariant> variants) {
        return JSON.writeValueAsString(variants == null ? Map.of() : variants);
    }

    @Override
    public Map<String, MediaVariant> convertToEntityAttribute(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        return JSON.readValue(json, TYPE);
    }
}
