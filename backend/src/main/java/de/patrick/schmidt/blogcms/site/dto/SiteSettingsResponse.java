package de.patrick.schmidt.blogcms.site.dto;

import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;

import java.util.Map;
import java.util.UUID;

/**
 * Site-Einstellungen für den Admin (ADR-022 Kapitel 4): alle Übersetzungen und das
 * aufgelöste Logo für die Vorschau ({@code null}, wenn keins gesetzt oder gelöscht).
 */
public record SiteSettingsResponse(
        Map<String, String> title,
        Map<String, String> tagline,
        UUID logoMediaId,
        PublicMediaResponse logo
) {}
