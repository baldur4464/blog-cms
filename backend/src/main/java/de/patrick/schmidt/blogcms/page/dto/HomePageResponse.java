package de.patrick.schmidt.blogcms.page.dto;

import java.util.List;
import java.util.UUID;

/** Aktuelle Startseite (ADR-020 Kapitel 5); {@code pageGroupId == null} = keine gesetzt. */
public record HomePageResponse(
        UUID pageGroupId,
        List<PageSummaryResponse> pages
) {}
