package de.patrick.schmidt.blogcms.media.dto;

import java.util.UUID;

/** Verwendung eines Mediums (ADR-021 Kapitel 4). */
public record MediaUsageResponse(
        Type type,
        UUID id,
        String title,
        String locale,
        Kind kind
) {
    /** {@code SITE}: installationsweite Einstellung (ADR-022), {@code id} ist dann {@code null}. */
    public enum Type { POST, PAGE, SITE }

    /** {@code OG_IMAGE}: Vorschaubild eines Inhalts, {@code DEFAULT_OG_IMAGE}: Site-Default (ADR-024). */
    public enum Kind { COVER, CONTENT, SECTION, LOGO, OG_IMAGE, DEFAULT_OG_IMAGE }
}
