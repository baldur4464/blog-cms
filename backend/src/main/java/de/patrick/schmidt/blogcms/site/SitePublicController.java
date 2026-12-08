package de.patrick.schmidt.blogcms.site;

import de.patrick.schmidt.blogcms.site.dto.PublicSiteResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Locale;

@Tag(name = "Site", description = "Site title, tagline, logo and languages")
@RestController
@RequestMapping("/api/public/v1/site")
@RequiredArgsConstructor
public class SitePublicController {

    private final SiteSettingsService siteSettingsService;

    @Operation(summary = "Get site information", description = "Everything a theme needs to start: title and tagline in the requested locale (falling back to the default locale), logo (null if none) and the configured languages.")
    @GetMapping
    public ResponseEntity<PublicSiteResponse> get(Locale locale) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .body(siteSettingsService.getPublic(locale.toLanguageTag()));
    }
}
