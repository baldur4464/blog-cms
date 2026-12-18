package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.page.dto.PageDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@Tag(name = "Pages", description = "Published pages and the home page")
@RestController
@RequestMapping("/api/public/v1/pages")
@RequiredArgsConstructor
public class PagePublicController {

    private final PageService pageService;

    @Operation(summary = "Get home page", description = "Published home page in the requested locale. 404 if no home page is set or it is not published in this locale – the frontend then shows the blog overview.")
    @GetMapping("/home")
    public ResponseEntity<PageDetailResponse> home(Locale locale) {
        return ResponseEntity.ok(pageService.findPublishedHome(locale.toLanguageTag()));
    }

    @Operation(summary = "Get published page by slug", description = "Sections with resolved media, categories and links. Includes `availableTranslations` for language switching. 404 if the page is not published in this locale.")
    @GetMapping("/{slug}")
    public ResponseEntity<PageDetailResponse> getBySlug(@PathVariable String slug, Locale locale) {
        return ResponseEntity.ok(pageService.findPublishedBySlug(slug, locale.toLanguageTag()));
    }
}
