package de.patrick.schmidt.blogcms.menu.dto;

import java.util.List;

/** Konfigurierte Menüpositionen und Grenzen (ADR-020 Kapitel 6). */
public record MenuConfigResponse(
        List<String> locations,
        int maxDepth,
        int maxItems
) {}
