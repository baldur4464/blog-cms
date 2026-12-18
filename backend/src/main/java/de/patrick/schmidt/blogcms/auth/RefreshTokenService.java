package de.patrick.schmidt.blogcms.auth;

import de.patrick.schmidt.blogcms.common.exception.AuthenticationFailedException;
import de.patrick.schmidt.blogcms.config.SecurityProperties;
import de.patrick.schmidt.blogcms.user.User;
import de.patrick.schmidt.blogcms.user.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecurityProperties securityProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    /** Creates a new opaque refresh token, persists its hash, and returns the plaintext. */
    @Transactional
    public String createToken(User user) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String plaintext = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = sha256(plaintext);

        Instant expiresAt = Instant.now()
                .plus(securityProperties.getJwt().getRefreshTokenTtl());

        RefreshToken token = RefreshToken.builder()
                .user(user)
                .tokenHash(hash)
                .expiresAt(expiresAt)
                .revoked(false)
                .build();

        refreshTokenRepository.save(token);
        return plaintext;
    }

    /**
     * Validates the plaintext token. If the found token is already revoked, all tokens
     * of that user are revoked (suspected theft).
     * <p>
     * {@code noRollbackFor}: revocations performed before a rejection must be committed,
     * otherwise the theft detection and the inactive-user revocation would be rolled back.
     *
     * @return the associated User if valid
     */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public User validateAndRotate(String plaintext, String newPlaintext) {
        String hash = sha256(plaintext);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> AuthenticationFailedException.of("error.auth.invalidRefreshToken"));

        if (token.isRevoked()) {
            // Suspected token theft — revoke everything
            refreshTokenRepository.revokeAllByUserId(token.getUser().getId());
            throw AuthenticationFailedException.of("error.auth.refreshRevoked");
        }

        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw AuthenticationFailedException.of("error.auth.refreshExpired");
        }

        User user = token.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            refreshTokenRepository.revokeAllByUserId(user.getId());
            throw AuthenticationFailedException.of("error.auth.accountInactive");
        }

        // Rotate: revoke old, issue new
        token.setRevoked(true);
        refreshTokenRepository.save(token);

        String newHash = sha256(newPlaintext);
        Instant expiresAt = Instant.now().plus(securityProperties.getJwt().getRefreshTokenTtl());

        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(newHash)
                .expiresAt(expiresAt)
                .revoked(false)
                .build());

        return user;
    }

    /** Invalidates all sessions of a user, e.g. on deactivation. */
    @Transactional
    public void revokeAllForUser(UUID userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    @Transactional
    public void revokeByPlaintext(String plaintext) {
        String hash = sha256(plaintext);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(t -> {
            t.setRevoked(true);
            refreshTokenRepository.save(t);
        });
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
