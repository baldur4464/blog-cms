package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.config.SiteProperties;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.context.request.WebRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Website im Modus {@code themed} (ADR-023 Kapitel 7):
 *
 * <pre>
 * /themes/{id}/**   → Dateien aus dist/ des installierten Themes
 * alles andere      → dist/index.html des aktiven Themes (SPA-Fallback)
 * </pre>
 *
 * Reservierte Pfade ({@code api}, {@code media}, {@code admin}, {@code themes}, Swagger, Actuator)
 * sowie Pfade mit Dateiendung im ersten Segment fallen nicht in den SPA-Fallback.
 */
@Hidden
@Controller
@RequiredArgsConstructor
public class ThemeDeliveryController {

    /** Erstes Pfadsegment, das nicht zur Website gehört. Regex wird auf das ganze Segment angewendet. */
    private static final String SITE_SEGMENT =
            "(?!(?:api|media|admin|themes|swagger-ui|api-docs|actuator|error)$)[^.]+";

    private static final CacheControl IMMUTABLE = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final SiteProperties siteProperties;
    private final ThemeService themeService;
    private final ThemeFileStore fileStore;
    private final ThemeContentSecurityPolicy csp;

    /** Gelesenes index.html je Datei, solange sich die Änderungszeit nicht ändert. */
    private final ConcurrentHashMap<Path, CachedHtml> htmlCache = new ConcurrentHashMap<>();

    private record CachedHtml(long modified, String html, String policy) {}

    @GetMapping("/themes/{id:[a-z0-9-]{2,50}}/**")
    public ResponseEntity<Resource> file(@PathVariable String id, HttpServletRequest request, WebRequest webRequest) {
        requireThemed();
        String prefix = request.getContextPath() + "/themes/" + id + "/";
        String decoded = URLDecoder.decode(request.getRequestURI().substring(prefix.length()), StandardCharsets.UTF_8);
        String relative = decoded.isEmpty() ? "index.html" : decoded;
        if (ThemePackageReader.checkPath(relative) != null) {
            throw ResourceNotFoundException.of("error.theme.fileNotFound", relative);
        }
        Path file = fileStore.distFile(id, relative)
                .orElseThrow(() -> ResourceNotFoundException.of("error.theme.fileNotFound", relative));
        if (relative.endsWith(".html")) {
            return html(file, HttpStatus.OK);
        }
        long modified = lastModified(file);
        if (webRequest.checkNotModified(modified)) {
            return null;   // 304 ist bereits gesetzt
        }
        // Vite legt gehashte Dateien unter assets/ ab → dürfen dauerhaft gecacht werden
        CacheControl cache = relative.startsWith("assets/") ? IMMUTABLE : CacheControl.noCache();
        return ResponseEntity.ok()
                .cacheControl(cache)
                .lastModified(modified)
                .contentType(MediaTypeFactory.getMediaType(file.getFileName().toString())
                        .orElse(MediaType.APPLICATION_OCTET_STREAM))
                .body(new FileSystemResource(file));
    }

    @GetMapping({"/", "/{first:" + SITE_SEGMENT + "}", "/{first:" + SITE_SEGMENT + "}/**"})
    public ResponseEntity<?> site() {
        requireThemed();
        return themeService.effectiveTheme()
                .flatMap(theme -> fileStore.distFile(theme.getId(), "index.html"))
                .<ResponseEntity<?>>map(index -> html(index, HttpStatus.OK))
                .orElseGet(ThemeDeliveryController::placeholder);
    }

    private ResponseEntity<Resource> html(Path file, HttpStatus status) {
        long modified = lastModified(file);
        CachedHtml cached = htmlCache.compute(file, (k, old) -> old != null && old.modified() == modified ? old : read(file, modified));
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noCache())   // Theme-Wechsel wirkt sofort
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Content-Security-Policy", cached.policy())
                .header("Referrer-Policy", "strict-origin-when-cross-origin")
                .body(new ByteArrayResource(cached.html().getBytes(StandardCharsets.UTF_8)));
    }

    private CachedHtml read(Path file, long modified) {
        try {
            String html = Files.readString(file, StandardCharsets.UTF_8);
            return new CachedHtml(modified, html, csp.forHtml(html));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Kein nutzbares Theme installiert (z. B. Entwicklung ohne mitgeliefertes Default-Theme). */
    private static ResponseEntity<String> placeholder() {
        String body = """
                <!doctype html><html><head><meta charset="utf-8"><title>blog-cms</title>
                <meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="font-family:system-ui,sans-serif;max-width:36rem;margin:15vh auto;padding:0 1rem;color:#333">
                <h1>Kein Theme installiert</h1>
                <p>Lade im Admin unter <em>Darstellung → Themes</em> ein Theme hoch und aktiviere es.</p>
                <p lang="en" style="color:#777">No theme installed. Upload and activate a theme in the admin under
                <em>Appearance → Themes</em>.</p></body></html>
                """;
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .cacheControl(CacheControl.noStore())
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
                .body(body);
    }

    private static long lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void requireThemed() {
        if (!siteProperties.isThemed()) {
            throw ResourceNotFoundException.of("error.theme.headless");
        }
    }
}
