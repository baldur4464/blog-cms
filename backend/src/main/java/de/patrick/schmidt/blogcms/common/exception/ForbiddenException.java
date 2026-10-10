package de.patrick.schmidt.blogcms.common.exception;

/** Fachlich fehlende Berechtigung, z. B. Rolle oder Ownership (ADR-013, ADR-015: 403 FORBIDDEN). */
public class ForbiddenException extends LocalizedException {

    private ForbiddenException(String messageKey, Object[] args) {
        super(messageKey, args);
    }

    public static ForbiddenException of(String messageKey, Object... args) {
        return new ForbiddenException(messageKey, args);
    }
}
