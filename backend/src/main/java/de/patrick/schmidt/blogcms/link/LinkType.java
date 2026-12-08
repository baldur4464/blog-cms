package de.patrick.schmidt.blogcms.link;

import java.util.EnumSet;
import java.util.Set;

/** Art eines Link-Ziels für Menüeinträge und Sektions-Buttons (ADR-020 Kapitel 6). */
public enum LinkType {
    /** Startseite. */
    HOME,
    /** Seite (Translation-Group), optional mit Sprungmarke. */
    PAGE,
    /** Blog-Übersicht. */
    BLOG,
    /** Kategorie-Archiv. */
    CATEGORY,
    /** Externe URL (http/https/mailto/tel). */
    URL,
    /** Sprungmarke auf derselben Seite – nur innerhalb von Sektionen. */
    ANCHOR,
    /** Nicht klickbare Überschrift – nur in Menüs. */
    NONE;

    public static final Set<LinkType> MENU_TYPES = EnumSet.complementOf(EnumSet.of(ANCHOR));
    public static final Set<LinkType> SECTION_TYPES = EnumSet.complementOf(EnumSet.of(NONE));
}
