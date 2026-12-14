package de.patrick.schmidt.blogcms.redirect;

/** Inhaltsart eines Slug-Redirects (ADR-024 Kapitel 8). */
public enum SlugRedirectType {
    /** Ziel: Post-Zeile der Sprache. */
    POST,
    /** Ziel: Seiten-Zeile der Sprache. */
    PAGE,
    /** Ziel: Kategorie; die Sprache steht im Redirect. */
    CATEGORY
}
