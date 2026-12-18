package de.patrick.schmidt.blogcms.media.dto;

import jakarta.validation.constraints.Size;

/**
 * Metadaten-Änderung (PATCH, ADR-021 Kapitel 6): {@code null} = unverändert,
 * leerer Text = Feld leeren (Titel fällt dann auf den Dateinamen zurück).
 */
public record UpdateMediaRequest(
        @Size(max = 255) String title,
        @Size(max = 500) String altText,
        @Size(max = 1000) String caption,
        @Size(max = 10000) String description
) {}
