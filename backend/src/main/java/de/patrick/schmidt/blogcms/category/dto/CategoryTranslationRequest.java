package de.patrick.schmidt.blogcms.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryTranslationRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        /** Optional: Slug explizit überschreiben (ADR-011 Kapitel 6); leer = unverändert. */
        @Size(max = 110) String slug
) {}
