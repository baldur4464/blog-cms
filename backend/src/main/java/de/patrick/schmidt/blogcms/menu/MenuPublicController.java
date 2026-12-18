package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.menu.dto.PublicMenuResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

@Tag(name = "Menus", description = "Navigation menus")
@RestController
@RequestMapping("/api/public/v1/menus")
@RequiredArgsConstructor
public class MenuPublicController {

    private final MenuService menuService;

    @Operation(summary = "Get menu", description = "Menu in the requested locale with structured link targets (no URLs). Items whose target is not available in this locale are omitted. Unknown location → 404.")
    @GetMapping("/{location}")
    public ResponseEntity<PublicMenuResponse> get(@PathVariable String location, Locale locale) {
        return ResponseEntity.ok(menuService.findPublic(location, locale.toLanguageTag()));
    }
}
