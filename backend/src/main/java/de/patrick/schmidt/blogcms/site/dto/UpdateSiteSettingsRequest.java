package de.patrick.schmidt.blogcms.site.dto;

import java.util.Map;
import java.util.UUID;

/**
 * Ersetzt alle Site-Einstellungen (ADR-022 Kapitel 4). Leere Übersetzungen werden entfernt,
 * {@code logoMediaId = null} entfernt das Logo.
 */
public record UpdateSiteSettingsRequest(
        Map<String, String> title,
        Map<String, String> tagline,
        UUID logoMediaId
) {}
