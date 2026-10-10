package de.patrick.schmidt.blogcms.tag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagTranslationRequest(
        @NotBlank @Size(max = 80) String name,
        /** Optional: Slug explizit überschreiben (ADR-011 Kapitel 6); leer = unverändert. */
        @Size(max = 90) String slug
) {}
