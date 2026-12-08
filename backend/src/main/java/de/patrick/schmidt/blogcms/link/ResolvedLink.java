package de.patrick.schmidt.blogcms.link;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Link-Ziel in einer konkreten Sprache für die Public API (ADR-020 Kapitel 7).
 * Bewusst keine fertige URL: das URL-Schema gehört dem Frontend (ADR-007).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResolvedLink(
        LinkType type,
        String slug,
        String anchor,
        String url
) {
    public static ResolvedLink of(LinkType type) {
        return new ResolvedLink(type, null, null, null);
    }
}
