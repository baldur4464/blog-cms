package de.patrick.schmidt.blogcms.post;

import de.patrick.schmidt.blogcms.redirect.dto.SlugRedirectResponse;
import de.patrick.schmidt.blogcms.common.CreatedResponse;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.post.dto.*;
import de.patrick.schmidt.blogcms.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Posts (Admin)", description = "Manage posts in all statuses")
@RestController
@RequestMapping("/api/admin/v1/posts")
@RequiredArgsConstructor
public class PostAdminController {

    private final PostService postService;

    @Operation(summary = "List posts", description = "All statuses; optional language filter and full-text search `q`.")
    @GetMapping
    public ResponseEntity<PageResponse<PostSummaryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @RequestParam(required = false) String locale,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(postService.findAll(locale, q, PageRequest.of(page, size, parseSort(sort))));
    }

    @Operation(summary = "Get post")
    @GetMapping("/{id}")
    public ResponseEntity<PostDetailResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(postService.findById(id));
    }

    @Operation(summary = "Create post", description = "Creates a DRAFT. Pass `translationOf` (post or translation group id) to add a language version to an existing translation group.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public ResponseEntity<PostDetailResponse> create(
            @Valid @RequestBody CreatePostRequest request,
            @AuthenticationPrincipal User currentUser) {
        PostDetailResponse created = postService.create(request, currentUser);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Update post", description = "The slug stays stable on title changes; pass `slug` to change it explicitly. AUTHOR may only edit own posts.")
    @PutMapping("/{id}")
    public ResponseEntity<PostDetailResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdatePostRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(postService.update(id, request, currentUser));
    }

    @Operation(summary = "Change post status", description = "Transitions and permissions per ADR-013: undefined transition → 409, insufficient role or foreign post → 403.")
    @PostMapping("/{id}/status")
    public ResponseEntity<PostDetailResponse> changeStatus(
            @PathVariable UUID id,
            @RequestParam PostStatus status,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(postService.changeStatus(id, status, currentUser));
    }

    @Operation(summary = "Delete or archive post", description = "DRAFT and ARCHIVED are deleted permanently, REVIEW and PUBLISHED are archived. AUTHOR may only delete own drafts.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        postService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    // ── Slug-Redirects (ADR-024 Kapitel 8) ──────────────────────────────────

    @Operation(summary = "List slug redirects", description = "Old slugs of this post that redirect (301) to its current URL. Created automatically when the slug of published content changes.")
    @GetMapping("/{id}/redirects")
    public ResponseEntity<List<SlugRedirectResponse>> redirects(@PathVariable UUID id) {
        return ResponseEntity.ok(postService.findRedirects(id));
    }

    @Operation(summary = "Delete slug redirect", description = "The old URL then answers 404.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}/redirects/{redirectId}")
    public ResponseEntity<Void> deleteRedirect(
            @PathVariable UUID id,
            @PathVariable UUID redirectId,
            @AuthenticationPrincipal User currentUser) {
        postService.deleteRedirect(id, redirectId, currentUser);
        return ResponseEntity.noContent().build();
    }

    private Sort parseSort(String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(dir, parts[0]);
    }
}
