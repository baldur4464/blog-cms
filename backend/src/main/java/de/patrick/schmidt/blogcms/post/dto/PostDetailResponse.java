package de.patrick.schmidt.blogcms.post.dto;

import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;
import de.patrick.schmidt.blogcms.post.Post;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PostDetailResponse(
        UUID id,
        String locale,
        UUID translationGroupId,
        String title,
        String slug,
        String excerpt,
        String content,
        String status,
        List<TranslationRef> availableTranslations,
        String authorUsername,
        UUID categoryId,
        String categoryName,
        List<UUID> tagIds,
        List<String> tags,
        UUID coverMediaId,
        String coverImageUrl,
        /** Titelbild mit Abmessungen, Alt-Text und Varianten (ADR-021 Kapitel 7). */
        PublicMediaResponse coverImage,
        /** SEO-Felder wie gespeichert, ohne Fallbacks (ADR-024 Kapitel 10). */
        String seoTitle,
        String seoDescription,
        UUID ogImageMediaId,
        PublicMediaResponse ogImage,
        boolean noindex,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt
) {
    /** Verweis auf eine Sprachversion derselben Übersetzungsgruppe (ADR-018 Kapitel 9). */
    public record TranslationRef(String locale, String slug) {}

    public static PostDetailResponse from(Post post, List<Post> groupSiblings, String categoryName, List<String> tagNames) {
        List<TranslationRef> translations = groupSiblings.stream()
                .sorted((a, b) -> a.getLocale().compareTo(b.getLocale()))
                .map(p -> new TranslationRef(p.getLocale(), p.getSlug()))
                .toList();
        return new PostDetailResponse(
                post.getId(),
                post.getLocale(),
                post.getTranslationGroupId(),
                post.getTitle(),
                post.getSlug(),
                post.getExcerpt(),
                post.getContent(),
                post.getStatus().name(),
                translations,
                post.getAuthor().getUsername(),
                post.getCategory() != null ? post.getCategory().getId() : null,
                categoryName,
                post.getTags().stream().map(t -> t.getId()).toList(),
                tagNames,
                post.getCoverMedia() != null ? post.getCoverMedia().getId() : null,
                post.getCoverMedia() != null ? post.getCoverMedia().getUrl() : null,
                PublicMediaResponse.from(post.getCoverMedia()),
                post.getSeoTitle(),
                post.getSeoDescription(),
                post.getOgImageMedia() != null ? post.getOgImageMedia().getId() : null,
                PublicMediaResponse.from(post.getOgImageMedia()),
                post.isNoindex(),
                post.getPublishedAt(),
                post.getCreatedAt(),
                post.getUpdatedAt()
        );
    }
}
