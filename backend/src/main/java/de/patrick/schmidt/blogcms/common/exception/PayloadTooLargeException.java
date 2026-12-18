package de.patrick.schmidt.blogcms.common.exception;

/** Datei überschreitet die konfigurierte Maximalgröße (ADR-015: 413 PAYLOAD_TOO_LARGE). */
public class PayloadTooLargeException extends LocalizedException {

    private PayloadTooLargeException(String messageKey, Object[] args) {
        super(messageKey, args);
    }

    public static PayloadTooLargeException of(String messageKey, Object... args) {
        return new PayloadTooLargeException(messageKey, args);
    }
}
