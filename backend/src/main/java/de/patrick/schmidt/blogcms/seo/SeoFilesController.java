package de.patrick.schmidt.blogcms.seo;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

/**
 * Sitemaps, {@code robots.txt} und RSS-Feeds unter der Website-Wurzel (ADR-024 Kapitel 7).
 * Der Sitemap-Index ist zusätzlich unter der Public API erreichbar, für Frontends auf
 * eigener Domain, die ihn durchreichen.
 */
@Tag(name = "SEO")
@RestController
@RequiredArgsConstructor
public class SeoFilesController {

    private static final MediaType XML = new MediaType("application", "xml", java.nio.charset.StandardCharsets.UTF_8);
    private static final MediaType RSS = new MediaType("application", "rss+xml", java.nio.charset.StandardCharsets.UTF_8);
    private static final MediaType TEXT = new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8);
    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final SeoFilesService service;

    @Hidden
    @GetMapping("/robots.txt")
    public ResponseEntity<String> robots() {
        return ResponseEntity.ok().contentType(TEXT).cacheControl(CACHE).body(service.robots());
    }

    @Hidden
    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemapIndex() {
        return xml(service.sitemapIndex(), XML);
    }

    @Operation(summary = "Sitemap index",
            description = "Same as `/sitemap.xml`. Lists the sitemaps for pages, posts and categories with absolute URLs. "
                    + "404 if `app.site.public-url` is not configured.")
    @GetMapping("/api/public/v1/sitemap.xml")
    public ResponseEntity<String> sitemapIndexApi() {
        return sitemapIndex();
    }

    @Hidden
    @GetMapping("/sitemap-pages.xml")
    public ResponseEntity<String> sitemapPages() {
        return xml(service.sitemapPages(), XML);
    }

    @Hidden
    @GetMapping("/sitemap-posts.xml")
    public ResponseEntity<String> sitemapPosts() {
        return xml(service.sitemapPosts(1), XML);
    }

    @Hidden
    @GetMapping("/sitemap-posts-{page:\\d{1,6}}.xml")
    public ResponseEntity<String> sitemapPosts(@PathVariable int page) {
        // Seite 1 hat nur einen Namen
        return page < 2 ? ResponseEntity.notFound().build() : xml(service.sitemapPosts(page), XML);
    }

    @Hidden
    @GetMapping("/sitemap-categories.xml")
    public ResponseEntity<String> sitemapCategories() {
        return xml(service.sitemapCategories(), XML);
    }

    @Hidden
    @GetMapping("/{locale:[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*}/feed.xml")
    public ResponseEntity<String> feed(@PathVariable String locale) {
        return xml(service.feed(locale), RSS);
    }

    @Hidden
    @GetMapping("/feed.xml")
    public ResponseEntity<Void> defaultFeed() {
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY)
                .location(URI.create(SeoFilesService.feedPath(service.defaultLocale())))
                .build();
    }

    private static ResponseEntity<String> xml(Optional<String> body, MediaType type) {
        return body.map(b -> ResponseEntity.ok().contentType(type).cacheControl(CACHE).body(b))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
