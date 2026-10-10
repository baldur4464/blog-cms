package de.patrick.schmidt.blogcms.user;

import de.patrick.schmidt.blogcms.auth.RefreshTokenService;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.common.exception.ConflictException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.user.dto.*;
import de.patrick.schmidt.blogcms.user.event.UserCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LocaleService localeService;
    private final ApplicationEventPublisher eventPublisher;
    private final RefreshTokenService refreshTokenService;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(Pageable pageable) {
        return PageResponse.from(userRepository.findAll(pageable), UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {
        return UserResponse.from(getOrThrow(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw ConflictException.of("error.user.usernameTaken", request.username());
        }
        if (userRepository.existsByEmail(request.email())) {
            throw ConflictException.of("error.user.emailTaken", request.email());
        }

        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(request.role())
                .status(UserStatus.ACTIVE)
                .build();

        User saved = userRepository.save(user);
        eventPublisher.publishEvent(new UserCreatedEvent(saved));
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request) {
        User user = getOrThrow(id);
        if (userRepository.existsByUsernameAndIdNot(request.username(), id)) {
            throw ConflictException.of("error.user.usernameTaken", request.username());
        }
        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw ConflictException.of("error.user.emailTaken", request.email());
        }
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setRole(request.role());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void deactivate(UUID id, User currentUser) {
        if (id.equals(currentUser.getId())) {
            throw BusinessException.of("error.user.selfDeactivate");
        }
        User user = getOrThrow(id);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        refreshTokenService.revokeAllForUser(id);
    }

    /** Setzt die persönliche UI-Sprache des Benutzers (ADR-018 Kapitel 3 / ADR-005 Patch). */
    @Transactional
    public UserResponse setPreferredLocale(UUID id, String localeTag) {
        String locale = localeService.match(localeTag)
                .map(Locale::toLanguageTag)
                .orElseThrow(() -> BusinessException.of("error.locale.unsupported", localeTag));
        User user = getOrThrow(id);
        user.setPreferredLocale(locale);
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void changePassword(UUID id, ChangePasswordRequest request) {
        User user = getOrThrow(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw BusinessException.of("error.user.wrongPassword");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw BusinessException.of("error.user.samePassword");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
    }

    @Transactional
    public void resetPassword(UUID id, ResetPasswordRequest request) {
        User user = getOrThrow(id);
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        // Der Admin kennt das neue Passwort – der Benutzer muss es beim nächsten Login ändern (ADR-009 Patch)
        user.setMustChangePassword(true);
        userRepository.save(user);
    }

    public User getOrThrow(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("error.user.notFound", id));
    }
}
