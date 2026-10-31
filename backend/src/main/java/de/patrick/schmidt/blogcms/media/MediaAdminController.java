package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.CreatedResponse;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.media.dto.MediaResponse;
import de.patrick.schmidt.blogcms.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Tag(name = "Media (Admin)", description = "Upload and manage files")
@RestController
@RequestMapping("/api/admin/v1/media")
@RequiredArgsConstructor
public class MediaAdminController {

    private final MediaService mediaService;

    @Operation(summary = "List media")
    @GetMapping
    public ResponseEntity<PageResponse<MediaResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(mediaService.findAll(PageRequest.of(page, size)));
    }

    @Operation(summary = "Get media")
    @GetMapping("/{id}")
    public ResponseEntity<MediaResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(mediaService.findById(id));
    }

    @Operation(summary = "Upload file", description = "JPEG, PNG, GIF, WebP or PDF. The type is detected from the file content, not from the name or Content-Type. Maximum size is configurable (default 10 MB).")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaResponse> upload(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User currentUser) {
        MediaResponse created = mediaService.upload(file, currentUser);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Delete media", description = "Deletes record and file; posts using it as cover image lose the reference.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        mediaService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
