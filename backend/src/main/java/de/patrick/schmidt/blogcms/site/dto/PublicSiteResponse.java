package de.patrick.schmidt.blogcms.site.dto;

import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;

import java.util.List;

/**
 * Alles, was ein Theme zum Start braucht (ADR-022 Kapitel 5). {@code title}/{@code tagline}
 * mit Fallback auf die Default-Locale; {@code tagline} und {@code logo} dürfen {@code null} sein.
 */
public record PublicSiteResponse(
        String locale,
        String title,
        String tagline,
        PublicMediaResponse logo,
        String defaultLocale,
        List<String> supportedLocales
) {}
