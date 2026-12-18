package de.patrick.schmidt.blogcms.media;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

/**
 * Erkennt den Dateityp anhand der Signatur (Magic Bytes) statt über den vom Client
 * gesendeten Content-Type oder die Dateiendung (ADR-008 Kapitel 7).
 * <p>
 * Nur hier bekannte Typen können hochgeladen werden; ein in {@code app.storage.allowed-types}
 * konfigurierter Typ ohne Signatur-Erkennung wird abgelehnt.
 */
public final class MediaTypeDetector {

    /** Anzahl Bytes, die für die Erkennung aller unterstützten Signaturen benötigt werden. */
    public static final int HEADER_LENGTH = 12;

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/gif", "gif",
            "image/webp", "webp",
            "application/pdf", "pdf"
    );

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] GIF87A = ascii("GIF87a");
    private static final byte[] GIF89A = ascii("GIF89a");
    private static final byte[] RIFF = ascii("RIFF");
    private static final byte[] WEBP = ascii("WEBP");
    private static final byte[] PDF = ascii("%PDF-");

    private MediaTypeDetector() {}

    public static Optional<String> detect(byte[] header) {
        if (startsWith(header, 0, JPEG)) return Optional.of("image/jpeg");
        if (startsWith(header, 0, PNG)) return Optional.of("image/png");
        if (startsWith(header, 0, GIF87A) || startsWith(header, 0, GIF89A)) return Optional.of("image/gif");
        if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP)) return Optional.of("image/webp");
        if (startsWith(header, 0, PDF)) return Optional.of("application/pdf");
        return Optional.empty();
    }

    /** Dateiendung für einen erkannten Typ – nie aus dem Original-Dateinamen abgeleitet. */
    public static String extensionFor(String mimeType) {
        String ext = EXTENSIONS.get(mimeType);
        if (ext == null) {
            throw new IllegalArgumentException("No extension for media type " + mimeType);
        }
        return ext;
    }

    private static boolean startsWith(byte[] data, int offset, byte[] signature) {
        return data.length >= offset + signature.length
                && Arrays.equals(data, offset, offset + signature.length, signature, 0, signature.length);
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
