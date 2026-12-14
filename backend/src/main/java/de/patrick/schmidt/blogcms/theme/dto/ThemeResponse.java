package de.patrick.schmidt.blogcms.theme.dto;

import de.patrick.schmidt.blogcms.theme.ThemeManifest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Installiertes Theme für den Admin (ADR-023 Kapitel 8–9).
 *
 * @param active      wird aktuell ausgeliefert
 * @param bundled     mit dem CMS ausgeliefert, nicht löschbar
 * @param intact      Dateien vollständig vorhanden ({@code dist/index.html})
 * @param screenshot  Vorschaubild vorhanden ({@code GET …/themes/{id}/screenshot})
 */
public record ThemeResponse(
        String id,
        String name,
        String version,
        String description,
        ThemeManifest.Author author,
        String license,
        String homepage,
        boolean active,
        boolean bundled,
        boolean intact,
        boolean screenshot,
        List<ThemeManifest.MenuLocation> menuLocations,
        List<String> sectionTypes,
        Map<String, String> routes,
        Instant installedAt,
        Instant updatedAt
) {}
