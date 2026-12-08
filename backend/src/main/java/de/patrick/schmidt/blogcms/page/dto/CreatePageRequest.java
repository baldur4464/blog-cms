package de.patrick.schmidt.blogcms.page.dto;

import de.patrick.schmidt.blogcms.page.section.PageSection;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreatePageRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank String locale,
        /** Optional: Seiten-ID oder Translation-Group, an die diese Sprachversion angehängt wird. */
        UUID translationOf,
        /** Optional: expliziter Slug; leer = aus dem Titel erzeugt. */
        @Size(max = 270) String slug,
        @Size(max = 255) String seoTitle,
        @Size(max = 500) String seoDescription,
        /** Vorschaubild (ADR-024 Kapitel 4). */
        UUID ogImageMediaId,
        /** {@code null} = {@code false}. */
        Boolean noindex,
        List<PageSection> sections
) {}
