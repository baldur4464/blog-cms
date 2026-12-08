package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.page.dto.HomePageResponse;
import de.patrick.schmidt.blogcms.page.dto.SetHomePageRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Home page (Admin)", description = "Choose which page is the site's landing page. EDITOR and ADMIN only.")
@RestController
@RequestMapping("/api/admin/v1/site/home")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
@RequiredArgsConstructor
public class HomePageAdminController {

    private final PageService pageService;

    @Operation(summary = "Get home page", description = "Translation group of the home page and all its language versions; `pageGroupId` is null if none is set.")
    @GetMapping
    public ResponseEntity<HomePageResponse> get() {
        return ResponseEntity.ok(pageService.getHome());
    }

    @Operation(summary = "Set home page", description = "Any language version may be passed; the whole translation group becomes the home page.")
    @PutMapping
    public ResponseEntity<HomePageResponse> set(@Valid @RequestBody SetHomePageRequest request) {
        return ResponseEntity.ok(pageService.setHome(request.pageId()));
    }

    @Operation(summary = "Unset home page", description = "The public frontend then falls back to the blog overview.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping
    public ResponseEntity<Void> clear() {
        pageService.clearHome();
        return ResponseEntity.noContent().build();
    }
}
