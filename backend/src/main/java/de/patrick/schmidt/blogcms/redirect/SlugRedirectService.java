package de.patrick.schmidt.blogcms.redirect;

import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.redirect.dto.SlugRedirectResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Redirects alter Slugs (ADR-024 Kapitel 8).
 * <ul>
 *   <li>Ändert sich der Slug eines veröffentlichten Inhalts, wird der alte Slug gespeichert.</li>
 *   <li>Ein Redirect zeigt auf den Inhalt, nicht auf einen Slug: Es entstehen keine Ketten,
 *       aufgelöst wird immer der aktuelle Slug.</li>
 *   <li>Wird ein alter Slug wieder vergeben, entfällt sein Redirect.</li>
 *   <li>Aufgelöst wird nur, wenn das Ziel veröffentlicht ist (Kategorien: Übersetzung existiert).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class SlugRedirectService {

    private final JdbcClient jdbc;

    /**
     * Merkt sich {@code oldSlug} nach einer Slug-Änderung. {@code newSlug} gibt seinen eigenen
     * Redirect frei, falls es einen gab (z. B. beim Zurückbenennen).
     */
    @Transactional
    public void slugChanged(SlugRedirectType type, String locale, UUID targetId, String oldSlug, String newSlug) {
        if (oldSlug == null || oldSlug.equals(newSlug)) {
            return;
        }
        slugTaken(type, locale, newSlug);
        jdbc.sql("""
                        INSERT INTO slug_redirect (entity_type, locale, old_slug, target_id)
                        VALUES (:type, :locale, :slug, :target)
                        ON CONFLICT (entity_type, locale, old_slug)
                        DO UPDATE SET target_id = EXCLUDED.target_id, created_at = now()""")
                .param("type", type.name())
                .param("locale", locale)
                .param("slug", oldSlug)
                .param("target", targetId)
                .update();
    }

    /** Ein Slug wird (wieder) vergeben: Ein Redirect mit diesem alten Slug entfällt. */
    @Transactional
    public void slugTaken(SlugRedirectType type, String locale, String slug) {
        if (slug == null) {
            return;
        }
        jdbc.sql("DELETE FROM slug_redirect WHERE entity_type = :type AND locale = :locale AND old_slug = :slug")
                .param("type", type.name())
                .param("locale", locale)
                .param("slug", slug)
                .update();
    }

    /** Aktueller Slug für einen alten Slug, falls das Ziel öffentlich erreichbar ist. */
    @Transactional(readOnly = true)
    public Optional<String> resolve(SlugRedirectType type, String locale, String oldSlug) {
        String target = switch (type) {
            case POST -> "JOIN posts t ON t.id = r.target_id AND t.locale = r.locale AND t.status = 'PUBLISHED'";
            case PAGE -> "JOIN pages t ON t.id = r.target_id AND t.locale = r.locale AND t.status = 'PUBLISHED'";
            case CATEGORY -> "JOIN category_translation t ON t.category_id = r.target_id AND t.locale = r.locale";
        };
        return jdbc.sql("SELECT t.slug FROM slug_redirect r " + target
                        + " WHERE r.entity_type = :type AND r.locale = :locale AND r.old_slug = :slug")
                .param("type", type.name())
                .param("locale", locale)
                .param("slug", oldSlug)
                .query(String.class)
                .optional()
                .filter(slug -> !slug.equals(oldSlug));
    }

    /** Redirects eines Inhalts, neueste zuerst. */
    @Transactional(readOnly = true)
    public List<SlugRedirectResponse> list(SlugRedirectType type, UUID targetId) {
        return jdbc.sql("""
                        SELECT id, locale, old_slug, created_at FROM slug_redirect
                        WHERE entity_type = :type AND target_id = :target
                        ORDER BY created_at DESC, old_slug""")
                .param("type", type.name())
                .param("target", targetId)
                .query((rs, i) -> {
                    Timestamp created = rs.getTimestamp("created_at");
                    return new SlugRedirectResponse(rs.getObject("id", UUID.class), rs.getString("locale"),
                            rs.getString("old_slug"), created == null ? null : created.toInstant());
                })
                .list();
    }

    /** Löscht einen Redirect des Inhalts; 404, wenn er nicht zu diesem Inhalt gehört. */
    @Transactional
    public void delete(SlugRedirectType type, UUID targetId, UUID redirectId) {
        int deleted = jdbc.sql("DELETE FROM slug_redirect WHERE id = :id AND entity_type = :type AND target_id = :target")
                .param("id", redirectId)
                .param("type", type.name())
                .param("target", targetId)
                .update();
        if (deleted == 0) {
            throw ResourceNotFoundException.of("error.redirect.notFound", redirectId);
        }
    }

    /** Alle Redirects eines gelöschten Inhalts. */
    @Transactional
    public void deleteAll(SlugRedirectType type, UUID targetId) {
        jdbc.sql("DELETE FROM slug_redirect WHERE entity_type = :type AND target_id = :target")
                .param("type", type.name())
                .param("target", targetId)
                .update();
    }

    /** Redirects einer gelöschten Sprachversion (Kategorie-Übersetzung). */
    @Transactional
    public void deleteAll(SlugRedirectType type, UUID targetId, String locale) {
        jdbc.sql("DELETE FROM slug_redirect WHERE entity_type = :type AND target_id = :target AND locale = :locale")
                .param("type", type.name())
                .param("target", targetId)
                .param("locale", locale)
                .update();
    }
}
