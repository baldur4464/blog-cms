package de.patrick.schmidt.blogcms.theme.dto;

import jakarta.validation.constraints.NotBlank;

public record ActivateThemeRequest(@NotBlank String id) {}
