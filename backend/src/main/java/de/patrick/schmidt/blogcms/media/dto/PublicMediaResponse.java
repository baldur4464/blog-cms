package de.patrick.schmidt.blogcms.media.dto;

import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaVariant;

import java.util.Map;
import java.util.UUID;

/** Einheitliche Medien-Darstellung der Public API (ADR-021 Kapitel 7). */
public record PublicMediaResponse(
        UUID id,
        String url,
        String mimeType,
        Integer width,
        Integer height,
        String alt,
        String caption,
        Map<String, MediaVariant> variants
) {
    public static PublicMediaResponse from(Media m) {
        return m == null ? null : new PublicMediaResponse(
                m.getId(), m.getUrl(), m.getMimeType(), m.getWidth(), m.getHeight(),
                m.getAltText(), m.getCaption(), m.getVariants());
    }
}
