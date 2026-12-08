package de.patrick.schmidt.blogcms.system;

import de.patrick.schmidt.blogcms.config.SiteProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/** Systeminfo für den Admin (ADR-023 Kapitel 8): blendet z. B. „Darstellung" ein oder aus. */
@Tag(name = "System (Admin)", description = "Installation info")
@RestController
@RequestMapping("/api/admin/v1/system")
@RequiredArgsConstructor
public class SystemAdminController {

    private final SiteProperties siteProperties;
    private final CmsVersion cmsVersion;

    /** @param siteMode {@code themed} oder {@code headless} */
    public record SystemInfoResponse(String siteMode, String version) {}

    @Operation(summary = "System info", description = "siteMode (themed | headless) and CMS version. Any logged-in user.")
    @GetMapping
    public ResponseEntity<SystemInfoResponse> get() {
        return ResponseEntity.ok(new SystemInfoResponse(
                siteProperties.getMode().name().toLowerCase(Locale.ROOT), cmsVersion.display()));
    }
}
