package de.patrick.schmidt.blogcms.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/** Seiten-Konfiguration (ADR-020 Kapitel 4 und 10). */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.pages")
public class PageProperties {

    /** Slugs, die mit festen Frontend-Routen kollidieren würden und für Seiten gesperrt sind. */
    private List<String> reservedSlugs = List.of(
            "blog", "category", "tag", "admin", "api", "login", "home", "search", "feed", "sitemap");

    /** Maximale Anzahl Sektionen je Seite. */
    private int maxSections = 50;

    public boolean isReserved(String slug) {
        return reservedSlugs.contains(slug);
    }
}
