package de.patrick.schmidt.blogcms.seo.dto;

import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;

import java.util.Map;
import java.util.UUID;

/**
 * SEO-Einstellungen der Website (ADR-024 Kapitel 4 und 9). {@code titleTemplate} je Sprache,
 * leer = {@code %s · Site-Titel}; {@code defaultOgImage} aufgelöst für die Vorschau.
 */
public record SeoSettingsResponse(
        Map<String, String> titleTemplate,
        UUID defaultOgImageId,
        PublicMediaResponse defaultOgImage,
        boolean indexingEnabled,
        boolean feedFullContent,
        String robotsExtra
) {}
