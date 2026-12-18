package de.patrick.schmidt.blogcms.system;

import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.seo.RouteResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Systeminfo für den Admin (ADR-023 Kapitel 8): blendet z. B. „Darstellung" ein oder aus. */
@Tag(name = "System (Admin)", description = "Installation info")
@RestController
@RequestMapping("/api/admin/v1/system")
@RequiredArgsConstructor
public class SystemAdminController {

    private final SiteProperties siteProperties;
    private final CmsVersion cmsVersion;
    private final RouteResolver routeResolver;
    private final UpdateCheckService updateCheckService;

    /**
     * @param siteMode  {@code themed} oder {@code headless}
     * @param publicUrl Basis-URL der Website, {@code null} wenn nicht konfiguriert (ADR-024 Kapitel 3)
     * @param routes    gültige Routen-Muster je Schlüssel, z. B. für Vorschauen im Admin
     * @param latestVersion neuere Release-Version, {@code null} wenn keine bekannt (ADR-025 Kapitel 8)
     * @param releaseUrl    Release-Notes zu {@code latestVersion}, sonst {@code null}
     */
    public record SystemInfoResponse(String siteMode, String version, String publicUrl, Map<String, String> routes,
                                     String latestVersion, String releaseUrl) {}

    @Operation(summary = "System info", description = "siteMode (themed | headless), CMS version, public website URL (null if not configured), the active route patterns and, if a newer release exists, latestVersion and releaseUrl (otherwise null). Any logged-in user.")
    @GetMapping
    public ResponseEntity<SystemInfoResponse> get() {
        Optional<UpdateCheckService.AvailableUpdate> update = updateCheckService.availableUpdate();
        return ResponseEntity.ok(new SystemInfoResponse(
                siteProperties.getMode().name().toLowerCase(Locale.ROOT),
                cmsVersion.display(),
                routeResolver.publicUrl().orElse(null),
                routeResolver.templates().asMap(),
                update.map(UpdateCheckService.AvailableUpdate::version).orElse(null),
                update.map(UpdateCheckService.AvailableUpdate::url).orElse(null)));
    }
}
