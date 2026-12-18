package de.patrick.schmidt.blogcms.auth.dto;

/** {@code passwordChangeRequired}: Frontend muss zum Passwortwechsel leiten (ADR-009 Patch). */
public record LoginResponse(String accessToken, boolean passwordChangeRequired) {}
