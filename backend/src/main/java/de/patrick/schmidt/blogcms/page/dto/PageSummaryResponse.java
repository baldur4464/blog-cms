package de.patrick.schmidt.blogcms.page.dto;

import de.patrick.schmidt.blogcms.page.Page;

import java.time.Instant;
import java.util.UUID;

public record PageSummaryResponse(
        UUID id,
        String locale,
        UUID translationGroupId,
        String title,
        String slug,
        String status,
        boolean home,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static PageSummaryResponse from(Page page, boolean home) {
        return new PageSummaryResponse(
                page.getId(),
                page.getLocale(),
                page.getTranslationGroupId(),
                page.getTitle(),
                page.getSlug(),
                page.getStatus().name(),
                home,
                page.getPublishedAt(),
                page.getCreatedAt(),
                page.getUpdatedAt()
        );
    }
}
