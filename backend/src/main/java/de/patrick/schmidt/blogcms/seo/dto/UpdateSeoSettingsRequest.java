package de.patrick.schmidt.blogcms.seo.dto;

import java.util.Map;
import java.util.UUID;

/**
 * Ersetzt alle SEO-Einstellungen (ADR-024 Kapitel 9). Leere Übersetzungen der Titel-Vorlage
 * werden entfernt; {@code null} bei den Schaltern = Default.
 */
public record UpdateSeoSettingsRequest(
        Map<String, String> titleTemplate,
        UUID defaultOgImageId,
        Boolean indexingEnabled,
        Boolean feedFullContent,
        String robotsExtra
) {}
