package de.patrick.schmidt.blogcms.menu.dto;

import de.patrick.schmidt.blogcms.link.ResolvedLink;

import java.util.List;
import java.util.UUID;

/** Menü einer Position in einer Sprache – nur erreichbare Einträge (ADR-020 Kapitel 6 und 7). */
public record PublicMenuResponse(
        String location,
        List<Item> items
) {
    public record Item(
            UUID id,
            String label,
            ResolvedLink target,
            boolean openInNewTab,
            List<Item> children
    ) {}
}
