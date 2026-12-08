package de.patrick.schmidt.blogcms.media.dto;

import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaVariant;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Admin-Darstellung eines Mediums inkl. Metadaten (ADR-021 Kapitel 6). */
public record MediaResponse(
        UUID id,
        String filename,
        String originalName,
        String mimeType,
        long size,
        String url,
        String title,
        String altText,
        String caption,
        String description,
        Integer width,
        Integer height,
        Map<String, MediaVariant> variants,
        Uploader uploadedBy,
        Instant createdAt,
        Instant updatedAt
) {
    public record Uploader(UUID id, String username) {}

    public static MediaResponse from(Media m) {
        return new MediaResponse(
                m.getId(), m.getFilename(), m.getOriginalName(),
                m.getMimeType(), m.getSize(), m.getUrl(),
                m.getTitle(), m.getAltText(), m.getCaption(), m.getDescription(),
                m.getWidth(), m.getHeight(), m.getVariants(),
                m.getUploadedBy() != null ? new Uploader(m.getUploadedBy().getId(), m.getUploadedBy().getUsername()) : null,
                m.getCreatedAt(), m.getUpdatedAt()
        );
    }
}
