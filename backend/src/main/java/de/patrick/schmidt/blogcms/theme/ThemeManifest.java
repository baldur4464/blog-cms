package de.patrick.schmidt.blogcms.theme;

import java.util.List;
import java.util.Map;

/**
 * {@code theme.json} (ADR-023 Kapitel 4). Wird erst nach erfolgreicher Prüfung durch den
 * {@link ThemeManifestValidator} erzeugt; unbekannte Felder werden ignoriert.
 */
public record ThemeManifest(
        String id,
        String name,
        String version,
        String description,
        Author author,
        String license,
        String homepage,
        Requires requires,
        List<MenuLocation> menuLocations,
        List<String> sectionTypes,
        Map<String, String> routes
) {
    public record Author(String name, String url) {}

    public record Requires(String api, String cms) {}

    /** Menüposition mit Beschriftung je Sprache. */
    public record MenuLocation(String key, Map<String, String> label) {}

    public List<String> menuLocationKeys() {
        return menuLocations.stream().map(MenuLocation::key).toList();
    }
}
