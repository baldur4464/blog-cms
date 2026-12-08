package de.patrick.schmidt.blogcms.page;

/** Statusmodell für Seiten (ADR-020 Kapitel 3) – ohne REVIEW, da Seiten nur EDITOR/ADMIN pflegen. */
public enum PageStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED
}
