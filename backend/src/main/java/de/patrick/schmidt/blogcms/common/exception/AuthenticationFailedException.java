package de.patrick.schmidt.blogcms.common.exception;

/** Login oder Token-Refresh fehlgeschlagen (ADR-015: 401 UNAUTHENTICATED). */
public class AuthenticationFailedException extends LocalizedException {

    private AuthenticationFailedException(String messageKey, Object[] args) {
        super(messageKey, args);
    }

    public static AuthenticationFailedException of(String messageKey, Object... args) {
        return new AuthenticationFailedException(messageKey, args);
    }
}
