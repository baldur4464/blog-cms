package de.patrick.schmidt.blogcms.seo;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Routen der Website, die das Backend kennen muss (ADR-024 Kapitel 3). */
public enum RouteType {
    HOME("/{locale}/"),
    PAGE("/{locale}/{slug}"),
    BLOG("/{locale}/blog"),
    POST("/{locale}/blog/{slug}"),
    CATEGORY("/{locale}/category/{slug}");

    /** Schema aus ADR-020 Kapitel 10, gilt ohne Deklaration. */
    private final String defaultPattern;

    RouteType(String defaultPattern) {
        this.defaultPattern = defaultPattern;
    }

    public String defaultPattern() {
        return defaultPattern;
    }

    /** Schlüssel in {@code theme.json} bzw. {@code app.site.routes}, z. B. {@code post}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Startseite und Blog-Übersicht haben keinen Slug. */
    public boolean hasSlug() {
        return this != HOME && this != BLOG;
    }

    public static Optional<RouteType> ofKey(String key) {
        return Arrays.stream(values()).filter(t -> t.key().equals(key)).findFirst();
    }
}
