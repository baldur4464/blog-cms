package de.patrick.schmidt.blogcms.common;

public enum ErrorCode {
    VALIDATION_FAILED,
    MALFORMED_REQUEST,
    UNAUTHENTICATED,
    TOKEN_EXPIRED,
    FORBIDDEN,
    NOT_FOUND,
    /** 404 mit {@code slug}: Der Inhalt hat einen neuen Slug (ADR-024 Kapitel 8). */
    MOVED,
    DUPLICATE_RESOURCE,
    STATUS_TRANSITION_INVALID,
    PASSWORD_CHANGE_REQUIRED,
    PAYLOAD_TOO_LARGE,
    UNSUPPORTED_MEDIA_TYPE,
    /** 429: zu viele Fehlversuche, z. B. Setup-Token (ADR-026 Kapitel 6). */
    TOO_MANY_REQUESTS,
    INTERNAL_ERROR
}
