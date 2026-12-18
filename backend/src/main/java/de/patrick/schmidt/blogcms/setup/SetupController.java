package de.patrick.schmidt.blogcms.setup;

import de.patrick.schmidt.blogcms.auth.AuthService;
import de.patrick.schmidt.blogcms.auth.dto.LoginResponse;
import de.patrick.schmidt.blogcms.setup.dto.SetupRequest;
import de.patrick.schmidt.blogcms.setup.dto.SetupStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Setup", description = "First-run setup wizard (ADR-026). Only available until the first user exists.")
@RestController
@RequestMapping("/api/setup/v1")
@RequiredArgsConstructor
public class SetupController {

    private final SetupService setupService;
    private final AuthService authService;

    @Operation(summary = "Setup status", description = "`required` is true until the first user exists.")
    @GetMapping("/status")
    public ResponseEntity<SetupStatusResponse> status() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(setupService.status());
    }

    @Operation(summary = "Set up the instance",
            description = "Creates the first admin and sets the site title. Requires the setup token from the "
                    + "environment (`SETUP_TOKEN`) or the server log. Responds like a login. "
                    + "404 once set up, 403 for a wrong token, 429 after 10 wrong tokens per minute, "
                    + "409 if another request finished the setup first.")
    @PostMapping
    public ResponseEntity<LoginResponse> setup(@Valid @RequestBody SetupRequest request,
                                               HttpServletRequest httpRequest,
                                               HttpServletResponse response) {
        var admin = setupService.setup(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok(authService.issueTokens(admin, response));
    }
}
