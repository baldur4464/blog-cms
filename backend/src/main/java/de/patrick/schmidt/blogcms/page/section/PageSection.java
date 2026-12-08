package de.patrick.schmidt.blogcms.page.section;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

/**
 * Eine Sektion einer Seite (ADR-020 Kapitel 4). Gleiche Form für Request, Speicherung
 * und Response; in der Public API ist {@code data} um aufgelöste Verweise ergänzt.
 *
 * @param id     stabile ID (vom Client erzeugt; fehlt sie, vergibt der Server eine)
 * @param type   Schlüssel aus {@link SectionType}
 * @param anchor optionale, pro Seite eindeutige Sprungmarke
 * @param data   typ-spezifische Felder
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PageSection(
        UUID id,
        String type,
        String anchor,
        JsonNode data
) {}
