package de.patrick.schmidt.blogcms.content;

/**
 * Ergebnis der Bereinigung (ADR-027 Kapitel 4).
 *
 * @param html  sicheres HTML aus dem erlaubten Vokabular
 * @param text  reiner Text, z. B. für die Suche
 * @param blank weder Text noch Bild vorhanden
 */
public record SanitizedHtml(String html, String text, boolean blank) {
}
