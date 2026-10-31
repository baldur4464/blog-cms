package de.patrick.schmidt.blogcms.category;

import de.patrick.schmidt.blogcms.category.dto.CategoryRequest;
import de.patrick.schmidt.blogcms.category.dto.CategoryResponse;
import de.patrick.schmidt.blogcms.category.dto.CategoryTranslationRequest;
import de.patrick.schmidt.blogcms.category.dto.CategoryTranslationResponse;
import de.patrick.schmidt.blogcms.common.CreatedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Categories (Admin)", description = "Manage categories and their translations")
@RestController
@RequestMapping("/api/admin/v1/categories")
@RequiredArgsConstructor
public class CategoryAdminController {

    private final CategoryService categoryService;

    @Operation(summary = "Get category", description = "Returned via its default-locale translation.")
    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(categoryService.findById(id));
    }

    @Operation(summary = "Create category", description = "Creates the category together with its mandatory default-locale translation.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        CategoryResponse created = categoryService.create(request);
        return CreatedResponse.of(created.id(), created);
    }

    @Operation(summary = "Delete category", description = "Hard delete including translations; assigned posts lose the category.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Übersetzungen (ADR-018 Kapitel 10) ────────────────────────────────────

    @Operation(summary = "List category translations")
    @GetMapping("/{id}/translations")
    public ResponseEntity<List<CategoryTranslationResponse>> translations(@PathVariable UUID id) {
        return ResponseEntity.ok(categoryService.findTranslations(id));
    }

    @Operation(summary = "Create or update category translation", description = "The slug is generated once and stays stable on renames; pass `slug` to change it explicitly.")
    @PutMapping("/{id}/translations/{locale}")
    public ResponseEntity<CategoryTranslationResponse> upsertTranslation(
            @PathVariable UUID id,
            @PathVariable String locale,
            @Valid @RequestBody CategoryTranslationRequest request) {
        return ResponseEntity.ok(categoryService.upsertTranslation(id, locale, request));
    }

    @Operation(summary = "Delete category translation", description = "The default-locale translation cannot be deleted.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{id}/translations/{locale}")
    public ResponseEntity<Void> deleteTranslation(@PathVariable UUID id, @PathVariable String locale) {
        categoryService.deleteTranslation(id, locale);
        return ResponseEntity.noContent().build();
    }
}
