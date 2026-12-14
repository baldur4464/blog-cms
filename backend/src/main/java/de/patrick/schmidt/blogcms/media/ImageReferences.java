package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Löst Verweise auf Bilder auf, z. B. Vorschaubilder für Suchmaschinen und Link-Vorschauen
 * (ADR-024 Kapitel 4). Fehlt das Medium oder ist es kein Bild, gibt es einen Feldfehler.
 */
@Component
@RequiredArgsConstructor
public class ImageReferences {

    private final MediaRepository mediaRepository;

    /** {@code null} bei {@code id == null} oder bei einem Fehler (dann in {@code violations}). */
    public Media resolve(UUID id, String field, FieldViolations violations) {
        if (id == null) {
            return null;
        }
        Media media = mediaRepository.findById(id).orElse(null);
        if (media == null) {
            violations.add(field, FieldViolations.NOT_FOUND, "error.field.referenceNotFound", id);
            return null;
        }
        if (!isImage(media)) {
            violations.add(field, FieldViolations.TYPE_MISMATCH, "error.media.notImage");
            return null;
        }
        return media;
    }

    public static boolean isImage(Media media) {
        return media != null && media.getMimeType() != null && media.getMimeType().startsWith("image/");
    }
}
