package de.patrick.schmidt.blogcms.menu.dto;

import java.util.List;
import java.util.Map;

/**
 * Angebotene Menüpositionen und Grenzen (ADR-020 Kapitel 6, ADR-023 Kapitel 8).
 *
 * @param labels          Beschriftung je Position und Sprache aus dem Theme-Manifest (leer ohne Theme)
 * @param unusedLocations gepflegte Menüs, die das aktive Theme nicht verwendet
 */
public record MenuConfigResponse(
        List<String> locations,
        int maxDepth,
        int maxItems,
        Map<String, Map<String, String>> labels,
        List<String> unusedLocations
) {}
