package de.patrick.schmidt.blogcms.menu;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Liefert die angebotenen Menüpositionen, z. B. aus dem Manifest des aktiven Themes
 * (ADR-023 Kapitel 8). Ohne Quelle bzw. bei {@code Optional.empty()} gelten
 * {@code app.menus.locations} (ADR-020 Kapitel 6). So hängt der Kern nicht vom Theme-Modul ab.
 */
public interface MenuLocationSource {

    /** Position mit Beschriftung je Sprache (leer = keine Beschriftung bekannt). */
    record Location(String key, Map<String, String> label) {}

    Optional<List<Location>> locations();
}
