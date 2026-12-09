package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.redirect.dto.SlugRedirectResponse;
import de.patrick.schmidt.blogcms.common.CreatedResponse;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.page.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Pages (Admin)", description = "Manage pages (one-pagers) built from sections. EDITOR and ADMIN only.")
@RestController
@RequestMapping("/api/admin/v1/pages")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
@RequiredArgsConstructor
public class PageAdminController {

    private final PageService pageService;

    @Operation(summary = "List pages", description = "All statuses; optional filters for language, status and search `q` (title/slug).")
    @GetMapping
    public ResponseEntity<PageResponse<PageSummaryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt,desc") String sort,
            @RequestParam(required = false) String locale,
            @RequestParam(required = false) PageStatus status,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(pageService.findAll(locale, status, q, PageRequest.of(page, size, parseSort(sort))));
    }

    @Operation(summary = "List section types", description = "Schema of all section types and their fields, for building editor forms.")
    @GetMapping("/section-types")
    public ResponseEntity<List<SectionTypeResponse>> sectionTypes() {
        return ResponseEntity.ok(pageService.sectionTypes());
    }

    @Operation(summary = "Get page", description = "Sections as stored (unresolved references).")
    @GetMapping("/{id}")
    public ResponseEntity<PageDetailResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(pageService.findById(id));
    }

    @Operation(summary = "Create page", description = "Creates a DRAFT. Pass `translationOf` (page or translation group id) to add a language version to an existing translation group. Invalid sections → 400 VALIDATION_FAILED with field paths such as `sections[1].data.title`.")
    @PostMapping
    public ResponseEntity<PageDetailResponse> create(@Valid @RequestBody CreatePageRequest request) {
        PageDetailResponse created = pageService.create(request);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Update page", description = "Replaces title, SEO fields and the complete section list. The slug stays stable on title changes; pass `slug` to change it explicitly.")
    @PutMapping("/{id}")
    public ResponseEntity<PageDetailResponse> update(@PathVariable UUID id, @Valid @RequestBody UpdatePageRequest request) {
        return ResponseEntity.ok(pageService.update(id, request));
    }

    @Operation(summary = "Change page status", description = "DRAFT ↔ PUBLISHED, DRAFT/PUBLISHED → ARCHIVED, ARCHIVED → DRAFT. Undefined transition → 409.")
    @PostMapping("/{id}/status")
    public ResponseEntity<PageDetailResponse> changeStatus(@PathVariable UUID id, @RequestParam PageStatus status) {
        return ResponseEntity.ok(pageService.changeStatus(id, status));
    }

    @Operation(summary = "Delete or archive page", description = "DRAFT and ARCHIVED are deleted permanently, PUBLISHED is archived.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        pageService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private Sort parseSort(String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(dir, parts[0]);
    }

    // ── Slug-Redirects (ADR-024 Kapitel 8) ──────────────────────────────────

    @Operation(summary = "List slug redirects", description = "Old slugs of this page that redirect (301) to its current URL. Created automatically when the slug of published content changes.")
    @GetMapping("/{id}/redirects")
    public ResponseEntity<List<SlugRedirectResponse>> redirects(@PathVariable UUID id) {
        return ResponseEntity.ok(pageService.findRedirects(id));
    }

    @Operation(summary = "Delete slug redirect", description = "The old URL then answers 404.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}/redirects/{redirectId}")
    public ResponseEntity<Void> deleteRedirect(
            @PathVariable UUID id,
            @PathVariable UUID redirectId) {
        pageService.deleteRedirect(id, redirectId);
        return ResponseEntity.noContent().build();
    }
}
