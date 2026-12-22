package de.patrick.schmidt.blogcms.page.section;

/** Feldarten im Sektionsschema (ADR-020 Kapitel 4). */
public enum FieldKind {
    /** Einzeiliger Text. */
    TEXT,
    /** Fließtext als HTML mit festem Vokabular (ADR-027). */
    HTML,
    /** Verweis auf ein Medium (UUID). Public API ergänzt das aufgelöste Medium. */
    MEDIA,
    /** Liste von Medien-Verweisen. */
    MEDIA_LIST,
    /** Link-Ziel ({@link de.patrick.schmidt.blogcms.link.LinkTarget}). */
    LINK,
    /** Ein Wert aus {@code values}. */
    ENUM,
    /** Ganzzahl im Bereich {@code min..max}. */
    INTEGER,
    /** Verweis auf eine Kategorie (UUID). */
    CATEGORY,
    /** Verschachteltes Objekt mit {@code fields}. */
    OBJECT,
    /** Liste von Objekten mit {@code fields}. */
    LIST
}
