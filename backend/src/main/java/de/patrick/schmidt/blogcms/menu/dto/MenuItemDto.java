package de.patrick.schmidt.blogcms.menu.dto;

import de.patrick.schmidt.blogcms.link.LinkTarget;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menüeintrag im Admin-API – gleiche Form für Lesen und Ersetzen (ADR-020 Kapitel 8).
 *
 * @param id       optional; bestehende Einträge behalten ihre ID
 * @param labels   Label je Locale, z. B. {@code {"de": "Leistungen", "en": "Services"}}
 * @param openInNewTab optional, {@code null} = {@code false}
 * @param children Unterpunkte (Tiefe begrenzt durch {@code app.menus.max-depth})
 */
public record MenuItemDto(
        UUID id,
        Map<String, String> labels,
        LinkTarget target,
        Boolean openInNewTab,
        List<MenuItemDto> children
) {
    public boolean opensInNewTab() {
        return Boolean.TRUE.equals(openInNewTab);
    }
}
