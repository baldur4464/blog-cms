package de.patrick.schmidt.blogcms.seo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Metadaten einer Route der Website (ADR-024 Kapitel 4): Grundlage für Head-Injection,
 * Client-Navigation im Theme und eigene Frontends. Absolute URLs ({@code canonical},
 * {@code alternates}, {@code openGraph.url}, {@code openGraph.image}) gibt es nur mit
 * {@code app.site.public-url}; ohne sie fehlen diese Felder.
 *
 * @param status   {@code 200}, {@code 404} oder {@code 301} (mit {@code location})
 * @param location Ziel bei {@code 301}, relativer Pfad
 * @param locale   Sprache der Route (kanonisches Tag)
 * @param path     kanonischer relativer Pfad, z. B. {@code /de/blog/mein-post}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SeoHead(
        int status,
        String location,
        String title,
        String description,
        String canonical,
        String robots,
        String locale,
        String path,
        List<Alternate> alternates,
        OpenGraph openGraph,
        Twitter twitter,
        List<Map<String, Object>> jsonLd,
        List<Feed> feeds
) {
    public record Alternate(String hreflang, String href) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OpenGraph(
            String type,
            String title,
            String description,
            String url,
            Image image,
            String siteName,
            String locale,
            List<String> localeAlternates,
            Instant publishedTime,
            Instant modifiedTime
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Image(String url, Integer width, Integer height, String alt) {}

    public record Twitter(String card) {}

    public record Feed(String title, String href) {}
}
