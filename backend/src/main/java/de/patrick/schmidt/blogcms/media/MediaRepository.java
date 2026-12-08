package de.patrick.schmidt.blogcms.media;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MediaRepository extends JpaRepository<Media, UUID>, JpaSpecificationExecutor<Media> {

    @Override
    @EntityGraph(attributePaths = "uploadedBy")
    Page<Media> findAll(Specification<Media> spec, Pageable pageable);

    /** Upload-Monate (UTC) für den Filter der Mediathek, neueste zuerst (ADR-021 Kapitel 5). */
    @Query(value = """
            SELECT DISTINCT to_char(created_at AT TIME ZONE 'UTC', 'YYYY-MM') AS month
            FROM media ORDER BY month DESC
            """, nativeQuery = true)
    List<String> findUploadMonths();

    @Query("SELECT m.id FROM Media m WHERE m.mimeType LIKE 'image/%' ORDER BY m.createdAt")
    List<UUID> findImageIds();
}
