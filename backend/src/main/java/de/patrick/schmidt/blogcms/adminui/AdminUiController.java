package de.patrick.schmidt.blogcms.adminui;

import de.patrick.schmidt.blogcms.seo.RouteResolver;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Liefert den gebauten Admin aus dem Image aus (ADR-026 Kapitel 3), in beiden Betriebsarten:
 *
 * <pre>
 * /admin/config.js  → Laufzeit-Konfiguration (API- und Website-Adresse)
 * /admin/assets/**  → Dateien mit Hash im Namen, dauerhaft cachebar
 * /admin/x.ext      → Datei aus classpath:admin/, sonst 404
 * /admin/**         → index.html (Routen der Single-Page-App)
 * </pre>
 *
 * Ohne gebauten Admin (Start aus der IDE) antwortet {@code /admin/} mit einem Hinweis;
 * entwickelt wird der Admin dann mit {@code npm run dev}.
 */
@Hidden
@Controller
@RequiredArgsConstructor
public class AdminUiController {

    static final String LOCATION = "admin/";
    private static final CacheControl IMMUTABLE = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final RouteResolver routes;
    private final JsonMapper jsonMapper;

    @GetMapping("/admin")
    public ResponseEntity<Void> redirect() {
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).location(URI.create("/admin/")).build();
    }

    /**
     * Wird vor dem App-Bundle geladen. Leere {@code apiUrl}: API auf derselben Origin.
     * {@code siteUrl}: öffentliche Adresse der Website, sonst {@code /}.
     */
    @GetMapping("/admin/config.js")
    public ResponseEntity<String> config() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("apiUrl", "");
        config.put("siteUrl", routes.publicUrl().map(url -> url + "/").orElse("/"));
        String body = "window.__BLOG_CMS_CONFIG__ = " + jsonMapper.writeValueAsString(config) + ";\n";
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(new MediaType("text", "javascript", StandardCharsets.UTF_8))
                .body(body);
    }

    @GetMapping("/admin/**")
    public ResponseEntity<Resource> file(HttpServletRequest request) {
        String prefix = request.getContextPath() + "/admin/";
        String relative = URLDecoder.decode(request.getRequestURI().substring(prefix.length()), StandardCharsets.UTF_8);
        if (!isSafe(relative)) {
            return ResponseEntity.notFound().build();
        }
        // Routen der App haben keine Dateiendung; alles mit Endung muss als Datei existieren
        if (hasExtension(relative)) {
            Resource file = new ClassPathResource(LOCATION + relative);
            if (!file.isReadable()) {
                return ResponseEntity.notFound().build();
            }
            CacheControl cache = relative.startsWith("assets/") ? IMMUTABLE : CacheControl.noCache();
            return ResponseEntity.ok()
                    .cacheControl(cache)
                    .contentType(MediaTypeFactory.getMediaType(relative).orElse(MediaType.APPLICATION_OCTET_STREAM))
                    .body(file);
        }
        Resource index = new ClassPathResource(LOCATION + "index.html");
        if (!index.isReadable()) {
            return notBundled();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .header("Referrer-Policy", "same-origin")
                .body(index);
    }

    /** Kein Ausbruch aus {@code classpath:admin/}. */
    static boolean isSafe(String relative) {
        if (relative.contains("\\") || relative.contains("\0") || relative.startsWith("/")) {
            return false;
        }
        for (String segment : relative.split("/", -1)) {
            if (segment.equals("..") || segment.equals(".")) {
                return false;
            }
        }
        return true;
    }

    static boolean hasExtension(String relative) {
        String last = relative.substring(relative.lastIndexOf('/') + 1);
        return last.lastIndexOf('.') > 0;
    }

    private static ResponseEntity<Resource> notBundled() {
        String body = """
                <!doctype html><html><head><meta charset="utf-8"><title>blog-cms admin</title></head>
                <body style="font-family:system-ui,sans-serif;max-width:36rem;margin:15vh auto;padding:0 1rem;color:#333">
                <h1>Admin not bundled</h1>
                <p>This build does not contain the admin. In development run <code>npm run dev</code> in
                <code>frontend/</code>; the Docker image contains it.</p></body></html>
                """;
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .cacheControl(CacheControl.noStore())
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body(new org.springframework.core.io.ByteArrayResource(body.getBytes(StandardCharsets.UTF_8)));
    }
}
