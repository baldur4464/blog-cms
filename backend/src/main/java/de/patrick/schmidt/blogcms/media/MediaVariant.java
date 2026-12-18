package de.patrick.schmidt.blogcms.media;

/** Verkleinerte Variante eines Bildes (ADR-021 Kapitel 2 „variants"). */
public record MediaVariant(String url, int width, int height, long size) {}
