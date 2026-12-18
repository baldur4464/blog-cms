package de.patrick.schmidt.blogcms.common.exception;

/** Zu viele Versuche in kurzer Zeit (429 mit {@code Retry-After}), z. B. Setup-Token (ADR-026). */
public class TooManyRequestsException extends LocalizedException {

    private final long retryAfterSeconds;

    private TooManyRequestsException(long retryAfterSeconds, String messageKey, Object[] args) {
        super(messageKey, args);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static TooManyRequestsException of(long retryAfterSeconds, String messageKey, Object... args) {
        return new TooManyRequestsException(retryAfterSeconds, messageKey, args);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
