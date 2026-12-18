package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.menu.dto.MenuConfigResponse;
import de.patrick.schmidt.blogcms.menu.dto.MenuDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Menus (Admin)", description = "Edit navigation menus per configured location. EDITOR and ADMIN only.")
@RestController
@RequestMapping("/api/admin/v1/menus")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
@RequiredArgsConstructor
public class MenuAdminController {

    private final MenuService menuService;

    @Operation(summary = "Menu configuration", description = "Configured locations (e.g. header, footer), maximum depth and item count.")
    @GetMapping
    public ResponseEntity<MenuConfigResponse> config() {
        return ResponseEntity.ok(menuService.config());
    }

    @Operation(summary = "Get menu", description = "Complete tree incl. labels in all languages. Unknown location → 404.")
    @GetMapping("/{location}")
    public ResponseEntity<MenuDto> get(@PathVariable String location) {
        return ResponseEntity.ok(menuService.findForAdmin(location));
    }

    @Operation(summary = "Replace menu", description = "Replaces the complete tree in one transaction. Items keep their id if passed. Invalid tree → 400 VALIDATION_FAILED with field paths such as `items[0].children[1].target.url`.")
    @PutMapping("/{location}")
    public ResponseEntity<MenuDto> replace(@PathVariable String location, @RequestBody MenuDto request) {
        return ResponseEntity.ok(menuService.replace(location, request.items()));
    }
}
