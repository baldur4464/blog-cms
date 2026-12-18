package de.patrick.schmidt.blogcms.page;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PageRepository extends JpaRepository<Page, UUID> {

    Optional<Page> findBySlugAndLocaleAndStatus(String slug, String locale, PageStatus status);

    Optional<Page> findByTranslationGroupIdAndLocaleAndStatus(UUID translationGroupId, String locale, PageStatus status);

    List<Page> findByTranslationGroupId(UUID translationGroupId);

    List<Page> findByTranslationGroupIdAndStatus(UUID translationGroupId, PageStatus status);

    /** Veröffentlichte Sprachversionen mehrerer Gruppen in einer Locale (Menü-/Link-Auflösung). */
    List<Page> findByTranslationGroupIdInAndLocaleAndStatus(Collection<UUID> groupIds, String locale, PageStatus status);

    @Query("SELECT DISTINCT p.translationGroupId FROM Page p WHERE p.translationGroupId IN :groupIds")
    List<UUID> findExistingGroupIds(@Param("groupIds") Collection<UUID> groupIds);

    boolean existsBySlugAndLocale(String slug, String locale);

    boolean existsBySlugAndLocaleAndIdNot(String slug, String locale, UUID id);

    @Query("""
            SELECT p FROM Page p
            WHERE (:status IS NULL OR p.status = :status)
              AND (:locale IS NULL OR p.locale = :locale)
              AND (CAST(:q AS String) IS NULL
                   OR LOWER(p.title) LIKE LOWER(CONCAT('%', CAST(:q AS String), '%'))
                   OR LOWER(p.slug)  LIKE LOWER(CONCAT('%', CAST(:q AS String), '%')))
            """)
    org.springframework.data.domain.Page<Page> search(
            @Param("status") PageStatus status,
            @Param("locale") String locale,
            @Param("q") String q,
            Pageable pageable);
}
