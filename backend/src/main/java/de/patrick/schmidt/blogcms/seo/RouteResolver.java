package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Zentrale Abbildung zwischen Inhalten und URLs der Website (ADR-024 Kapitel 3):
 * Inhalt → URL für Sitemap, Canonical, hreflang und Feeds; Pfad → Inhalt für
 * Head-Injection und Redirects.
 * <p>
 * Muster kommen aus dem aktiven Theme ({@link RouteSource}), sonst aus {@code app.site.routes},
 * sonst gilt das Schema aus ADR-020 Kapitel 10. Absolute URLs gibt es nur mit
 * {@code app.site.public-url}.
 */
@Slf4j
@Component
public class RouteResolver {

    /** Zugeordneter Pfad mit geprüfter Locale (kanonisches Sprach-Tag). */
    public record RouteMatch(RouteType type, String locale, String slug) {}

    private record Cached(Map<String, String> declared, RouteTemplates templates) {}

    private final SiteProperties siteProperties;
    private final LocaleService localeService;
    private final ObjectProvider<RouteSource> routeSources;
    private final Optional<String> publicUrl;
    private final AtomicReference<Cached> cache = new AtomicReference<>();

    public RouteResolver(SiteProperties siteProperties, LocaleService localeService,
                         ObjectProvider<RouteSource> routeSources) {
        this.siteProperties = siteProperties;
        this.localeService = localeService;
        this.routeSources = routeSources;
        this.publicUrl = normalizePublicUrl(siteProperties.getPublicUrl());
    }

    /** Basis-URL ohne abschließenden Schrägstrich, z. B. {@code https://example.com}. */
    public Optional<String> publicUrl() {
        return publicUrl;
    }

    /** Aktuell gültige Muster. */
    public RouteTemplates templates() {
        Map<String, String> declared = routeSources.orderedStream()
                .map(RouteSource::routes)
                .flatMap(Optional::stream)
                .findFirst()
                .orElseGet(() -> siteProperties.getRoutes() == null ? Map.of() : siteProperties.getRoutes());
        Cached cached = cache.get();
        if (cached != null && cached.declared().equals(declared)) {
            return cached.templates();
        }
        RouteTemplates templates = RouteTemplates.of(declared, problem ->
                log.warn("Ignoring invalid route declaration ({}), using the default instead", problem));
        cache.set(new Cached(Map.copyOf(declared), templates));
        return templates;
    }

    /** Relativer Pfad, z. B. {@code /de/blog/mein-post}. */
    public String path(RouteType type, String locale, String slug) {
        return templates().path(type, locale, slug);
    }

    /** Absolute URL; leer ohne {@code app.site.public-url}. */
    public Optional<String> url(RouteType type, String locale, String slug) {
        return absolute(path(type, locale, slug));
    }

    /** Macht einen Pfad absolut; leer ohne {@code app.site.public-url}. */
    public Optional<String> absolute(String path) {
        return publicUrl.map(base -> base + (path.startsWith("/") ? path : "/" + path));
    }

    /**
     * Ordnet einen Pfad einer Route zu. Query und Fragment werden ignoriert. Die Locale muss
     * unterstützt sein; enthält das Muster keine, gilt die Default-Locale. Ob der Inhalt
     * existiert, prüft der Aufrufer.
     */
    public Optional<RouteMatch> match(String path) {
        if (path == null || path.isEmpty()) {
            return Optional.empty();
        }
        String clean = path;
        int cut = indexOfAny(clean, '?', '#');
        if (cut >= 0) {
            clean = clean.substring(0, cut);
        }
        if (!clean.startsWith("/")) {
            clean = "/" + clean;
        }
        for (RouteTemplates.Match m : templates().matches(clean)) {
            Optional<String> locale = m.locale() == null
                    ? Optional.of(localeService.getDefaultLocale().toLanguageTag())
                    : supportedLocale(m.locale());
            if (locale.isPresent()) {
                return Optional.of(new RouteMatch(m.type(), locale.get(), m.slug()));
            }
        }
        return Optional.empty();
    }

    /** Nur exakte Treffer (ohne Groß-/Kleinschreibung) – {@code /de-at/} ist nicht {@code /de/}. */
    private Optional<String> supportedLocale(String tag) {
        return localeService.getSupportedLocales().stream()
                .map(Locale::toLanguageTag)
                .filter(t -> t.equalsIgnoreCase(tag))
                .findFirst();
    }

    private static int indexOfAny(String s, char a, char b) {
        int i = s.indexOf(a), j = s.indexOf(b);
        return i < 0 ? j : j < 0 ? i : Math.min(i, j);
    }

    static Optional<String> normalizePublicUrl(String value) {
        if (value == null || value.isBlank()) {
            log.info("app.site.public-url is not set: no absolute URLs, sitemap or feeds (ADR-024)");
            return Optional.empty();
        }
        String trimmed = value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null
                    || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("http(s) URL without query expected");
            }
            return Optional.of(trimmed);
        } catch (IllegalArgumentException e) {
            log.warn("Ignoring invalid app.site.public-url '{}': {}", value, e.getMessage());
            return Optional.empty();
        }
    }
}
