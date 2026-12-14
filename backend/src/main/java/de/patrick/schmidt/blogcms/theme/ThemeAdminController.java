package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.theme.dto.ActivateThemeRequest;
import de.patrick.schmidt.blogcms.theme.dto.ThemeCompatibilityResponse;
import de.patrick.schmidt.blogcms.theme.dto.ThemeResponse;
import de.patrick.schmidt.blogcms.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Themes verwalten (ADR-023 Kapitel 8). Nur ADMIN; im Modus {@code headless} immer 404. */
@Tag(name = "Themes (Admin)", description = "Install, activate and delete themes")
@RestController
@RequestMapping("/api/admin/v1/themes")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ThemeAdminController {

    private final ThemeService themeService;

    @Operation(summary = "List installed themes", description = "Incl. active, bundled and whether the files are intact.")
    @GetMapping
    public ResponseEntity<List<ThemeResponse>> list() {
        return ResponseEntity.ok(themeService.list());
    }

    @Operation(summary = "Install or update a theme",
            description = "ZIP with theme.json, screenshot.png (optional) and dist/. An upload with an installed id is an update "
                    + "and needs a higher version (409 otherwise, unless force=true). Invalid package → 400 VALIDATION_FAILED "
                    + "with codes THEME_PACKAGE_INVALID, THEME_FILE_FORBIDDEN, THEME_MANIFEST_INVALID, THEME_INCOMPATIBLE.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ThemeResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean force,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(themeService.upload(file, force, currentUser));
    }

    @Operation(summary = "Get theme")
    @GetMapping("/{id}")
    public ResponseEntity<ThemeResponse> get(@PathVariable String id) {
        return ResponseEntity.ok(themeService.get(id));
    }

    @Operation(summary = "Activate theme", description = "The website switches immediately. Check /{id}/compatibility first.")
    @PutMapping("/active")
    public ResponseEntity<ThemeResponse> activate(@Valid @RequestBody ActivateThemeRequest request) {
        themeService.activate(request.id());
        return ResponseEntity.ok(themeService.get(request.id()));
    }

    @Operation(summary = "Compatibility check",
            description = "Warnings before activating: section types of published pages and maintained menus the theme does not support.")
    @GetMapping("/{id}/compatibility")
    public ResponseEntity<ThemeCompatibilityResponse> compatibility(@PathVariable String id) {
        return ResponseEntity.ok(themeService.compatibility(id));
    }

    @Operation(summary = "Delete theme", description = "The active theme and bundled themes cannot be deleted (409).")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        themeService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Preview image", description = "screenshot.png from the package; 404 if none.")
    @GetMapping("/{id}/screenshot")
    public ResponseEntity<Resource> screenshot(@PathVariable String id) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noCache())
                .body(new FileSystemResource(themeService.screenshot(id)));
    }
}
