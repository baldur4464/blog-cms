package de.patrick.schmidt.blogcms.media.dto;

import java.util.UUID;

/** Verwendung eines Mediums (ADR-021 Kapitel 4). */
public record MediaUsageResponse(
        Type type,
        UUID id,
        String title,
        String locale,
        Kind kind
) {
    public enum Type { POST, PAGE }

    public enum Kind { COVER, CONTENT, SECTION }
}
