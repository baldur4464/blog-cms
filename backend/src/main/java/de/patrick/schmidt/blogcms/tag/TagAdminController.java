package de.patrick.schmidt.blogcms.tag;

import de.patrick.schmidt.blogcms.common.CreatedResponse;
import de.patrick.schmidt.blogcms.tag.dto.TagRequest;
import de.patrick.schmidt.blogcms.tag.dto.TagResponse;
import de.patrick.schmidt.blogcms.tag.dto.TagTranslationRequest;
import de.patrick.schmidt.blogcms.tag.dto.TagTranslationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Tags (Admin)", description = "Manage tags and their translations")
@RestController
@RequestMapping("/api/admin/v1/tags")
@RequiredArgsConstructor
public class TagAdminController {

    private final TagService tagService;

    @Operation(summary = "Get tag", description = "Returned via its default-locale translation.")
    @GetMapping("/{id}")
    public ResponseEntity<TagResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(tagService.findById(id));
    }

    @Operation(summary = "Create tag", description = "Creates the tag together with its mandatory default-locale translation.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public ResponseEntity<TagResponse> create(@Valid @RequestBody TagRequest request) {
        TagResponse created = tagService.create(request);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Delete tag", description = "Hard delete including translations and post assignments.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        tagService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Übersetzungen (ADR-018 Kapitel 10) ────────────────────────────────────

    @Operation(summary = "List tag translations")
    @GetMapping("/{id}/translations")
    public ResponseEntity<List<TagTranslationResponse>> translations(@PathVariable UUID id) {
        return ResponseEntity.ok(tagService.findTranslations(id));
    }

    @Operation(summary = "Create or update tag translation", description = "The slug is generated once and stays stable on renames; pass `slug` to change it explicitly.")
    @PutMapping("/{id}/translations/{locale}")
    public ResponseEntity<TagTranslationResponse> upsertTranslation(
            @PathVariable UUID id,
            @PathVariable String locale,
            @Valid @RequestBody TagTranslationRequest request) {
        return ResponseEntity.ok(tagService.upsertTranslation(id, locale, request));
    }

    @Operation(summary = "Delete tag translation", description = "The default-locale translation cannot be deleted.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}/translations/{locale}")
    public ResponseEntity<Void> deleteTranslation(@PathVariable UUID id, @PathVariable String locale) {
        tagService.deleteTranslation(id, locale);
        return ResponseEntity.noContent().build();
    }
}
