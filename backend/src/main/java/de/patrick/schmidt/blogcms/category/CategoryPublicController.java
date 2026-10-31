package de.patrick.schmidt.blogcms.category;

import de.patrick.schmidt.blogcms.category.dto.CategoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@Tag(name = "Categories", description = "Published taxonomy")
@RestController
@RequestMapping("/api/public/v1/categories")
@RequiredArgsConstructor
public class CategoryPublicController {

    private final CategoryService categoryService;

    @Operation(summary = "List categories", description = "Localized labels; missing translations fall back to the default locale (`translated=false`).")
    @GetMapping
    public ResponseEntity<List<CategoryResponse>> list(Locale locale) {
        return ResponseEntity.ok(categoryService.findAllLocalized(locale.toLanguageTag()));
    }
}
