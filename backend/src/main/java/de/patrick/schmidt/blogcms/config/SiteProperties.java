package de.patrick.schmidt.blogcms.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Betriebsart der Installation (ADR-023 Kapitel 3). */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.site")
public class SiteProperties {

    public enum Mode {
        /** Das CMS hostet die Website: aktives Theme unter {@code /}. */
        THEMED,
        /** Nur API und Admin; die Website ist ein separates Frontend. */
        HEADLESS
    }

    private Mode mode = Mode.THEMED;

    /**
     * Öffentliche Basis-URL der Website, z. B. {@code https://example.com} (ADR-024 Kapitel 3).
     * Pflicht für absolute URLs; ohne sie gibt es keine Sitemap und keine Feeds.
     */
    private String publicUrl;

    /**
     * Routen-Muster der Website, wenn kein Theme sie deklariert (Modus {@code headless}),
     * z. B. {@code post: /{locale}/blog/{slug}}. Fehlende Schlüssel = Schema aus ADR-020 Kapitel 10.
     */
    private Map<String, String> routes = new LinkedHashMap<>();

    public boolean isThemed() {
        return mode == Mode.THEMED;
    }
}
