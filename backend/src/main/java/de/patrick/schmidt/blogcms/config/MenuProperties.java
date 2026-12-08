package de.patrick.schmidt.blogcms.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Menü-Konfiguration (ADR-020 Kapitel 6). Positionen sind Konfiguration statt Enum,
 * damit Themes später eigene Positionen mitbringen können.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.menus")
public class MenuProperties {

    private List<String> locations = List.of("header", "footer");

    /** Maximale Verschachtelungstiefe (1 = flach, 2 = Hauptpunkt → Unterpunkte). */
    private int maxDepth = 2;

    /** Maximale Anzahl Einträge je Menü (über alle Ebenen). */
    private int maxItems = 50;

    @PostConstruct
    void validate() {
        if (locations == null || locations.isEmpty()) {
            throw new IllegalStateException("app.menus.locations must not be empty");
        }
        if (locations.stream().anyMatch(l -> l == null || !l.matches("[a-z0-9-]{1,50}"))) {
            throw new IllegalStateException("app.menus.locations must match [a-z0-9-]{1,50}: " + locations);
        }
        if (maxDepth < 1) {
            throw new IllegalStateException("app.menus.max-depth must be >= 1");
        }
    }
}
