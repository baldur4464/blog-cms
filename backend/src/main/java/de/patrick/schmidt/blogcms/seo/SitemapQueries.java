package de.patrick.schmidt.blogcms.seo;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Leichte Abfragen für Sitemaps (ADR-024 Kapitel 7): nur veröffentlichte Inhalte ohne
 * {@code noindex}, nur die Spalten, die eine Sitemap braucht. Bewusst per SQL, damit große
 * Sitemaps keine Entities laden.
 */
@Component
@RequiredArgsConstructor
class SitemapQueries {

    /** Sprachversion eines Inhalts mit Gruppe für hreflang. */
    record Row(String locale, String slug, UUID groupId, Instant updatedAt) {}

    private final JdbcClient jdbc;

    long countPosts() {
        return jdbc.sql("SELECT count(*) FROM posts WHERE status = 'PUBLISHED' AND noindex = false")
                .query(Long.class).single();
    }

    List<Row> posts(int offset, int limit) {
        return jdbc.sql("""
                        SELECT locale, slug, translation_group_id, updated_at FROM posts
                        WHERE status = 'PUBLISHED' AND noindex = false
                        ORDER BY coalesce(published_at, created_at) DESC, id
                        OFFSET :offset LIMIT :limit""")
                .param("offset", offset)
                .param("limit", limit)
                .query(SitemapQueries::row)
                .list();
    }

    /** Alle indexierbaren Sprachversionen der Gruppen – für hreflang. */
    List<Row> postsInGroups(Collection<UUID> groupIds) {
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT locale, slug, translation_group_id, updated_at FROM posts
                        WHERE status = 'PUBLISHED' AND noindex = false AND translation_group_id IN (:groups)""")
                .param("groups", groupIds)
                .query(SitemapQueries::row)
                .list();
    }

    /** Indexierbare Seiten ohne die Startseite (die hat ihre eigene Route). */
    List<Row> pages(Optional<UUID> homeGroupId) {
        return jdbc.sql("""
                        SELECT locale, slug, translation_group_id, updated_at FROM pages
                        WHERE status = 'PUBLISHED' AND noindex = false
                          AND (CAST(:home AS uuid) IS NULL OR translation_group_id <> CAST(:home AS uuid))
                        ORDER BY title""")
                .param("home", homeGroupId.map(UUID::toString).orElse(null))
                .query(SitemapQueries::row)
                .list();
    }

    /** Startseite je Sprache: {@code noindex} und Änderungszeit. */
    List<Row> homePages(UUID homeGroupId) {
        return jdbc.sql("""
                        SELECT locale, CASE WHEN noindex THEN 'noindex' ELSE '' END AS slug,
                               translation_group_id, updated_at FROM pages
                        WHERE status = 'PUBLISHED' AND translation_group_id = :group""")
                .param("group", homeGroupId)
                .query(SitemapQueries::row)
                .list();
    }

    /** Neuester Post je Sprache – als {@code lastmod} der Blog-Übersicht. */
    List<Row> latestPostPerLocale() {
        return jdbc.sql("""
                        SELECT locale, '' AS slug, NULL::uuid AS translation_group_id, max(updated_at) AS updated_at
                        FROM posts WHERE status = 'PUBLISHED' GROUP BY locale""")
                .query(SitemapQueries::row)
                .list();
    }

    /**
     * Kategorie-Übersetzungen mit mindestens einem veröffentlichten Post derselben Sprache;
     * {@code groupId} ist die Kategorie-ID.
     */
    List<Row> categories() {
        return jdbc.sql("""
                        SELECT ct.locale, ct.slug, ct.category_id AS translation_group_id, max(p.updated_at) AS updated_at
                        FROM category_translation ct
                        JOIN posts p ON p.category_id = ct.category_id AND p.locale = ct.locale AND p.status = 'PUBLISHED'
                        GROUP BY ct.locale, ct.slug, ct.category_id
                        ORDER BY ct.slug""")
                .query(SitemapQueries::row)
                .list();
    }

    private static Row row(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        Timestamp updated = rs.getTimestamp("updated_at");
        return new Row(rs.getString("locale"), rs.getString("slug"),
                rs.getObject("translation_group_id", UUID.class), updated == null ? null : updated.toInstant());
    }
}
