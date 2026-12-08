package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.CreatedResponse;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.media.dto.MediaResponse;
import de.patrick.schmidt.blogcms.media.dto.MediaUsageResponse;
import de.patrick.schmidt.blogcms.media.dto.UpdateMediaRequest;
import de.patrick.schmidt.blogcms.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Media (Admin)", description = "Upload and manage files")
@RestController
@RequestMapping("/api/admin/v1/media")
@RequiredArgsConstructor
public class MediaAdminController {

    private static final int MAX_PAGE_SIZE = 100;

    private final MediaService mediaService;

    @Operation(summary = "Search media",
            description = "q searches title, original name, alt text and caption. type: image|document. month: YYYY-MM (UTC). "
                    + "sort: createdAt,desc (default) | createdAt,asc | title,asc | size,desc. ids: only these media.")
    @GetMapping
    public ResponseEntity<PageResponse<MediaResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) List<UUID> ids,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), MediaSearch.sort(sort));
        return ResponseEntity.ok(mediaService.search(new MediaSearch(q, type, month, ids), pageable));
    }

    @Operation(summary = "Upload months", description = "Months (YYYY-MM, UTC) with at least one upload, newest first.")
    @GetMapping("/months")
    public ResponseEntity<List<String>> months() {
        return ResponseEntity.ok(mediaService.uploadMonths());
    }

    @Operation(summary = "Get media")
    @GetMapping("/{id}")
    public ResponseEntity<MediaResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(mediaService.findById(id));
    }

    @Operation(summary = "Media usages", description = "Posts (cover image, content) and pages (sections) referencing this media.")
    @GetMapping("/{id}/usages")
    public ResponseEntity<List<MediaUsageResponse>> usages(@PathVariable UUID id) {
        return ResponseEntity.ok(mediaService.usages(id));
    }

    @Operation(summary = "Upload file", description = "JPEG, PNG, GIF, WebP or PDF. The type is detected from the file content, not from the name or Content-Type. Maximum size is configurable (default 10 MB). Images get dimensions and resized variants.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaResponse> upload(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User currentUser) {
        MediaResponse created = mediaService.upload(file, currentUser);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Update metadata", description = "Fields left out (null) stay unchanged; an empty string clears the field.")
    @PatchMapping("/{id}")
    public ResponseEntity<MediaResponse> update(@PathVariable UUID id, @Valid @RequestBody UpdateMediaRequest request) {
        return ResponseEntity.ok(mediaService.update(id, request));
    }

    @Operation(summary = "Delete media", description = "Deletes record, file and variants; posts using it as cover image lose the reference.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        mediaService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Regenerate image variants", description = "Re-reads dimensions and recreates all image sizes (ADMIN only).")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/regenerate")
    public ResponseEntity<Map<String, Integer>> regenerate() {
        return ResponseEntity.ok(Map.of("processed", mediaService.regenerateAll()));
    }
}
