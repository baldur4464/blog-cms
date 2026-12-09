package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.seo.dto.SeoHead;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@Tag(name = "SEO", description = "Metadata for website routes (ADR-024)")
@RestController
@RequestMapping("/api/public/v1/seo")
@RequiredArgsConstructor
public class SeoPublicController {

    private final SeoHeadService seoHeadService;

    @Operation(summary = "Metadata for a website path",
            description = "Title, description, canonical URL, robots, hreflang alternates, Open Graph, Twitter and JSON-LD for a path of the website, using the active route patterns. "
                    + "The call itself always succeeds: unknown paths and unpublished content return `status: 404` in the body; "
                    + "an old slug of published content returns `status: 301` with `location` (the current path, query preserved). "
                    + "Absolute URLs (canonical, alternates, og:url, og:image) are only present if `app.site.public-url` is configured.")
    @GetMapping
    public ResponseEntity<SeoHead> get(
            @Parameter(description = "Path of the website, optionally with query, e.g. `/de/blog/my-post` or `/de/blog?page=2`")
            @RequestParam String path) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .body(seoHeadService.resolve(path));
    }
}
