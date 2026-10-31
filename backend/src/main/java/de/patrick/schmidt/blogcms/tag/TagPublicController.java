package de.patrick.schmidt.blogcms.tag;

import de.patrick.schmidt.blogcms.tag.dto.TagResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@Tag(name = "Tags", description = "Published taxonomy")
@RestController
@RequestMapping("/api/public/v1/tags")
@RequiredArgsConstructor
public class TagPublicController {

    private final TagService tagService;

    @Operation(summary = "List tags", description = "Localized labels; missing translations fall back to the default locale (`translated=false`).")
    @GetMapping
    public ResponseEntity<List<TagResponse>> list(Locale locale) {
        return ResponseEntity.ok(tagService.findAllLocalized(locale.toLanguageTag()));
    }
}
