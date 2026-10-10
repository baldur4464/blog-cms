package de.patrick.schmidt.blogcms.common.exception;

import org.springframework.security.core.AuthenticationException;

/**
 * Access Token ist abgelaufen (ADR-015: 401 TOKEN_EXPIRED).
 * Signalisiert dem Client, dass ein Refresh sinnvoll ist.
 */
public class TokenExpiredException extends AuthenticationException {

    public TokenExpiredException() {
        super("Access token expired");
    }
}
