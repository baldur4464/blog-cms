package de.patrick.schmidt.blogcms.setup.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Einrichtung (ADR-026 Kapitel 6): erster Admin und Website-Titel in der Default-Sprache.
 * Benutzer- und Passwortregeln wie bei {@code CreateUserRequest} (ADR-009); höchstens 72 Zeichen,
 * weil BCrypt längere Passwörter nicht verarbeitet.
 */
public record SetupRequest(
        @NotBlank @Size(max = 200) String token,
        @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[a-zA-Z0-9_.-]+") String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String siteTitle,
        @Size(max = 255) String tagline,
        /** Sprache der Admin-Oberfläche, z. B. {@code de}; ungültig oder leer = keine Vorgabe. */
        @Size(max = 35) String adminLocale
) {}
