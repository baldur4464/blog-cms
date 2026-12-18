package de.patrick.schmidt.blogcms.page.dto;

import de.patrick.schmidt.blogcms.page.section.PageSection;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record UpdatePageRequest(
        @NotBlank @Size(max = 200) String title,
        /** Optional: Slug explizit überschreiben (ADR-011 Kapitel 6); leer = unverändert. */
        @Size(max = 270) String slug,
        @Size(max = 255) String seoTitle,
        @Size(max = 500) String seoDescription,
        /** Vorschaubild (ADR-024 Kapitel 4). */
        UUID ogImageMediaId,
        /** {@code null} = {@code false}. */
        Boolean noindex,
        /** Vollständige Sektionsliste; ersetzt die bisherigen Sektionen. */
        List<PageSection> sections
) {}
