package de.patrick.schmidt.blogcms.site;

import de.patrick.schmidt.blogcms.site.dto.SiteSettingsResponse;
import de.patrick.schmidt.blogcms.site.dto.UpdateSiteSettingsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Site settings (Admin)", description = "Site title, tagline and logo. Read: EDITOR and ADMIN, change: ADMIN only.")
@RestController
@RequestMapping("/api/admin/v1/site/settings")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
@RequiredArgsConstructor
public class SiteSettingsAdminController {

    private final SiteSettingsService siteSettingsService;

    @Operation(summary = "Get site settings", description = "All translations of title and tagline plus the resolved logo for previews.")
    @GetMapping
    public ResponseEntity<SiteSettingsResponse> get() {
        return ResponseEntity.ok(siteSettingsService.getForAdmin());
    }

    @Operation(summary = "Replace site settings", description = "Replaces all values in one transaction. Empty translations are removed, `logoMediaId: null` removes the logo. A title in the default locale is required. Invalid values → 400 VALIDATION_FAILED with field paths such as `title.de`.")
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SiteSettingsResponse> update(@RequestBody UpdateSiteSettingsRequest request) {
        return ResponseEntity.ok(siteSettingsService.update(request));
    }
}
