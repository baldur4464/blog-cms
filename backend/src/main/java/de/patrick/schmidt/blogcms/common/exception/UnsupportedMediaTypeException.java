package de.patrick.schmidt.blogcms.common.exception;

/** Dateityp ist nicht erlaubt oder nicht erkennbar (ADR-015: 415 UNSUPPORTED_MEDIA_TYPE). */
public class UnsupportedMediaTypeException extends LocalizedException {

    private UnsupportedMediaTypeException(String messageKey, Object[] args) {
        super(messageKey, args);
    }

    public static UnsupportedMediaTypeException of(String messageKey, Object... args) {
        return new UnsupportedMediaTypeException(messageKey, args);
    }
}
