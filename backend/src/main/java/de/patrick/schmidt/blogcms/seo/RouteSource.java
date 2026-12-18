package de.patrick.schmidt.blogcms.seo;

import java.util.Map;
import java.util.Optional;

/**
 * Liefert die deklarierten Routen-Muster, z. B. aus dem Manifest des aktiven Themes
 * (ADR-024 Kapitel 3). Ohne Quelle bzw. bei {@code Optional.empty()} gilt {@code app.site.routes}.
 * So hängt der Kern nicht vom Theme-Modul ab.
 */
public interface RouteSource {

    /** Muster je Routen-Schlüssel ({@code home}, {@code post}, …); fehlende Schlüssel = Default. */
    Optional<Map<String, String>> routes();
}
