package de.patrick.schmidt.blogcms.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Hinweis auf neue Versionen (ADR-025 Kapitel 8). */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.update-check")
public class UpdateCheckProperties {

    /** {@code false} = keine Anfrage an GitHub, kein Hinweis im Admin ({@code UPDATE_CHECK_ENABLED}). */
    private boolean enabled = true;

    /** Neuestes Release (GitHub-API). */
    private String url = "https://api.github.com/repos/baldur4464/blog-cms/releases/latest";

    /** Abstand zwischen zwei Abfragen. */
    private Duration interval = Duration.ofHours(24);
}
