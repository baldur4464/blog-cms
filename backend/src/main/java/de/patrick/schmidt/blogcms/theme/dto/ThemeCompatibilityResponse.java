package de.patrick.schmidt.blogcms.theme.dto;

import java.util.List;

/**
 * Warnungen vor dem Aktivieren (ADR-023 Kapitel 8) – kein Blocker.
 *
 * @param unsupportedSectionTypes Sektionstypen veröffentlichter Seiten, die das Theme nicht darstellt
 * @param unusedMenuLocations     gepflegte Menüs, deren Position das Theme nicht kennt
 */
public record ThemeCompatibilityResponse(
        String themeId,
        List<SectionTypeUsage> unsupportedSectionTypes,
        List<MenuLocationUsage> unusedMenuLocations
) {
    /** {@code pages} = Anzahl veröffentlichter Seiten (je Sprache gezählt). */
    public record SectionTypeUsage(String type, long pages) {}

    public record MenuLocationUsage(String location, long items) {}

    public boolean compatible() {
        return unsupportedSectionTypes.isEmpty() && unusedMenuLocations.isEmpty();
    }
}
