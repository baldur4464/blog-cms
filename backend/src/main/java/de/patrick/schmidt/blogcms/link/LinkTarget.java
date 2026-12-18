package de.patrick.schmidt.blogcms.link;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * Sprachneutrales Link-Ziel, wie es gespeichert und im Admin-API ausgetauscht wird
 * (ADR-020 Kapitel 6). Nur die zum {@link #type()} passenden Felder sind gesetzt.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LinkTarget(
        LinkType type,
        UUID pageGroupId,
        UUID categoryId,
        String url,
        String anchor
) {
    /** Entfernt Felder, die für den Typ keine Bedeutung haben. */
    public LinkTarget normalized() {
        if (type == null) {
            return this;
        }
        return switch (type) {
            case PAGE -> new LinkTarget(type, pageGroupId, null, null, blankToNull(anchor));
            case CATEGORY -> new LinkTarget(type, null, categoryId, null, null);
            case URL -> new LinkTarget(type, null, null, url != null ? url.trim() : null, null);
            case ANCHOR -> new LinkTarget(type, null, null, null, anchor);
            case HOME, BLOG, NONE -> new LinkTarget(type, null, null, null, null);
        };
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
