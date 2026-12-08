package de.patrick.schmidt.blogcms.page.dto;

import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;
import de.patrick.schmidt.blogcms.page.Page;
import de.patrick.schmidt.blogcms.page.section.PageSection;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Seite inkl. Sektionen. Admin: Sektionen wie gespeichert; Public: mit aufgelösten
 * Medien, Kategorien und Links (ADR-020 Kapitel 7).
 */
public record PageDetailResponse(
        UUID id,
        String locale,
        UUID translationGroupId,
        String title,
        String slug,
        String seoTitle,
        String seoDescription,
        /** Vorschaubild und noindex (ADR-024 Kapitel 10). */
        UUID ogImageMediaId,
        PublicMediaResponse ogImage,
        boolean noindex,
        String status,
        boolean home,
        List<PageSection> sections,
        List<TranslationRef> availableTranslations,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt
) {
    /** Verweis auf eine Sprachversion derselben Übersetzungsgruppe (ADR-018 Kapitel 9). */
    public record TranslationRef(UUID id, String locale, String slug, String status) {}

    public static PageDetailResponse from(Page page, List<PageSection> sections, List<Page> groupSiblings, boolean home) {
        List<TranslationRef> translations = groupSiblings.stream()
                .sorted(Comparator.comparing(Page::getLocale))
                .map(p -> new TranslationRef(p.getId(), p.getLocale(), p.getSlug(), p.getStatus().name()))
                .toList();
        return new PageDetailResponse(
                page.getId(),
                page.getLocale(),
                page.getTranslationGroupId(),
                page.getTitle(),
                page.getSlug(),
                page.getSeoTitle(),
                page.getSeoDescription(),
                page.getOgImageMedia() != null ? page.getOgImageMedia().getId() : null,
                PublicMediaResponse.from(page.getOgImageMedia()),
                page.isNoindex(),
                page.getStatus().name(),
                home,
                sections,
                translations,
                page.getPublishedAt(),
                page.getCreatedAt(),
                page.getUpdatedAt()
        );
    }
}
