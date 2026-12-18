package de.patrick.schmidt.blogcms.post;

import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.post.dto.PostDetailResponse;
import de.patrick.schmidt.blogcms.post.dto.PostSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@Tag(name = "Posts", description = "Published posts")
@RestController
@RequestMapping("/api/public/v1/posts")
@RequiredArgsConstructor
public class PostPublicController {

    private final PostService postService;

    @Operation(summary = "List published posts", description = "Only posts in the requested locale. Filter by category/tag slug and full-text search `q`; sorted by `publishedAt` by default.")
    @GetMapping
    public ResponseEntity<PageResponse<PostSummaryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "publishedAt,desc") String sort,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String q,
            Locale locale) {
        return ResponseEntity.ok(
                postService.findPublished(category, tag, locale.toLanguageTag(), q, PageRequest.of(page, size, parseSort(sort))));
    }

    @Operation(summary = "Get published post by slug", description = "Includes `availableTranslations` for language switching. 404 if the post is not published in this locale.")
    @GetMapping("/{slug}")
    public ResponseEntity<PostDetailResponse> getBySlug(@PathVariable String slug, Locale locale) {
        return ResponseEntity.ok(postService.findPublishedBySlug(slug, locale.toLanguageTag()));
    }

    private Sort parseSort(String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(dir, parts[0]);
    }
}
