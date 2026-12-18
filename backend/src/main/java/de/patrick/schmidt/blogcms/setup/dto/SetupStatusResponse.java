package de.patrick.schmidt.blogcms.setup.dto;

/**
 * {@code required}: Die Instanz ist noch nicht eingerichtet (ADR-026 Kapitel 6).
 * {@code publicUrl}: konfigurierte Adresse der Website ({@code SITE_PUBLIC_URL}), {@code null} wenn
 * nicht gesetzt oder die Einrichtung abgeschlossen ist.
 */
public record SetupStatusResponse(boolean required, String publicUrl) {}
