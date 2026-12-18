package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.seo.dto.SeoSettingsResponse;
import de.patrick.schmidt.blogcms.seo.dto.UpdateSeoSettingsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "SEO settings (Admin)", description = "Title template, default preview image, indexing, feed and robots.txt options (ADR-024). Read: EDITOR and ADMIN, change: ADMIN only.")
@RestController
@RequestMapping("/api/admin/v1/seo/settings")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
@RequiredArgsConstructor
public class SeoSettingsAdminController {

    private final SeoSettingsService seoSettingsService;

    @Operation(summary = "Get SEO settings")
    @GetMapping
    public ResponseEntity<SeoSettingsResponse> get() {
        return ResponseEntity.ok(seoSettingsService.getForAdmin());
    }

    @Operation(summary = "Replace SEO settings", description = "Replaces all values in one transaction. A title template must contain `%s`. Invalid values → 400 VALIDATION_FAILED with field paths such as `titleTemplate.de`.")
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SeoSettingsResponse> update(@RequestBody UpdateSeoSettingsRequest request) {
        return ResponseEntity.ok(seoSettingsService.update(request));
    }
}
