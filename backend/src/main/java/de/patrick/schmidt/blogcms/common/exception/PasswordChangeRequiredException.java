package de.patrick.schmidt.blogcms.common.exception;

/** Passwortwechsel erforderlich, bevor weitere Admin-Aktionen erlaubt sind (ADR-009 Patch: 403). */
public class PasswordChangeRequiredException extends LocalizedException {

    private PasswordChangeRequiredException(String messageKey, Object[] args) {
        super(messageKey, args);
    }

    public static PasswordChangeRequiredException of(String messageKey, Object... args) {
        return new PasswordChangeRequiredException(messageKey, args);
    }
}
