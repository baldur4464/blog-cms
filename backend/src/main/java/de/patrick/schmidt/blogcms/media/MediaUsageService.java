package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.media.dto.MediaUsageResponse;
import de.patrick.schmidt.blogcms.media.dto.MediaUsageResponse.Kind;
import de.patrick.schmidt.blogcms.media.dto.MediaUsageResponse.Type;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ermittelt bei Abfrage, wo ein Medium verwendet wird (ADR-021 Kapitel 4).
 * <p>
 * Bewusst per SQL auf den Tabellen statt über die Repositories von Post/Page,
 * damit das Medien-Paket nicht von den Inhalts-Paketen abhängt.
 */
@Service
@RequiredArgsConstructor
public class MediaUsageService {

    private final JdbcClient jdbc;

    public List<MediaUsageResponse> findUsages(Media media) {
        List<MediaUsageResponse> usages = new ArrayList<>();
        usages.addAll(query(
                "SELECT id, title, locale FROM posts WHERE cover_media_id = :value ORDER BY title",
                media.getId(), Type.POST, Kind.COVER));
        // Vorschaubilder (ADR-024 Kapitel 4)
        usages.addAll(query(
                "SELECT id, title, locale FROM posts WHERE og_image_media_id = :value ORDER BY title",
                media.getId(), Type.POST, Kind.OG_IMAGE));
        usages.addAll(query(
                "SELECT id, title, locale FROM pages WHERE og_image_media_id = :value ORDER BY title",
                media.getId(), Type.PAGE, Kind.OG_IMAGE));
        usages.addAll(query(
                "SELECT id, title, locale FROM pages WHERE sections::text LIKE :value ORDER BY title",
                "%" + media.getId() + "%", Type.PAGE, Kind.SECTION));
        // Base-URL ohne Endung trifft Original und alle Varianten (<uuid>-<größe>.<ext>)
        usages.addAll(query(
                "SELECT id, title, locale FROM posts WHERE content LIKE :value ESCAPE '\\' ORDER BY title",
                "%" + MediaSearch.escapeLike(baseUrl(media.getUrl())) + "%", Type.POST, Kind.CONTENT));
        // Site-Logo (ADR-022 Kapitel 3)
        Integer logo = jdbc.sql("SELECT count(*) FROM site_setting WHERE key = 'site.logo_media_id' AND value = :value")
                .param("value", media.getId().toString())
                .query(Integer.class)
                .single();
        if (logo > 0) {
            usages.add(new MediaUsageResponse(Type.SITE, null, null, null, Kind.LOGO));
        }
        Integer ogDefault = jdbc.sql("SELECT count(*) FROM site_setting WHERE key = 'seo.default_og_image_id' AND value = :value")
                .param("value", media.getId().toString())
                .query(Integer.class)
                .single();
        if (ogDefault > 0) {
            usages.add(new MediaUsageResponse(Type.SITE, null, null, null, Kind.DEFAULT_OG_IMAGE));
        }
        return usages;
    }

    private List<MediaUsageResponse> query(String sql, Object value, Type type, Kind kind) {
        return jdbc.sql(sql)
                .param("value", value)
                .query((rs, i) -> new MediaUsageResponse(
                        type, rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("locale"), kind))
                .list();
    }

    /** {@code /media/2026/12/<uuid>.jpg} → {@code /media/2026/12/<uuid>} */
    static String baseUrl(String url) {
        int dot = url.lastIndexOf('.');
        return dot > url.lastIndexOf('/') ? url.substring(0, dot) : url;
    }
}
