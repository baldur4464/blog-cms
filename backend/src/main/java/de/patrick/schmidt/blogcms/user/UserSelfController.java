package de.patrick.schmidt.blogcms.user;

import de.patrick.schmidt.blogcms.user.dto.ChangePasswordRequest;
import de.patrick.schmidt.blogcms.user.dto.PreferredLocaleRequest;
import de.patrick.schmidt.blogcms.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Selbstverwaltung des angemeldeten Benutzers (ADR-005 Patch).
 * Nicht auf ADMIN beschränkt — jeder authentifizierte Nutzer setzt nur seine eigene Präferenz.
 */
@Tag(name = "Account", description = "Settings of the logged-in user")
@RestController
@RequestMapping("/api/admin/v1/users/me")
@RequiredArgsConstructor
public class UserSelfController {

    private final UserService userService;

    @Operation(summary = "Set own UI language", description = "Affects UI and error messages, not content language.")
    @PutMapping("/preferred-locale")
    public ResponseEntity<UserResponse> setPreferredLocale(
            @Valid @RequestBody PreferredLocaleRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.setPreferredLocale(currentUser.getId(), request.preferredLocale()));
    }

    @Operation(summary = "Change own password", description = "Clears a pending forced password change. Afterwards call `POST /api/auth/refresh` for a token without the `pwdChange` claim.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal User currentUser) {
        userService.changePassword(currentUser.getId(), request);
        return ResponseEntity.noContent().build();
    }
}
