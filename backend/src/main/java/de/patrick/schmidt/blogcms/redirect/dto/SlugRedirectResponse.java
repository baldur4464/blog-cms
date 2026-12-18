package de.patrick.schmidt.blogcms.redirect.dto;

import java.time.Instant;
import java.util.UUID;

/** Alter Slug, der per 301 auf die aktuelle URL des Inhalts zeigt (ADR-024 Kapitel 8). */
public record SlugRedirectResponse(UUID id, String locale, String oldSlug, Instant createdAt) {}
