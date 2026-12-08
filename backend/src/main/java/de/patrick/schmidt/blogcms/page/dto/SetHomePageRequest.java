package de.patrick.schmidt.blogcms.page.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Eine beliebige Sprachversion genügt – die Translation-Group wird abgeleitet. */
public record SetHomePageRequest(@NotNull UUID pageId) {}
