package de.patrick.schmidt.blogcms.menu.dto;

import java.util.List;

/** Kompletter Menübaum einer Position im Admin-API. */
public record MenuDto(
        String location,
        List<MenuItemDto> items
) {}
