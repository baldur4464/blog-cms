package de.patrick.schmidt.blogcms.media;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    /**
     * Speichert eine bereits validierte Datei und gibt den relativen Pfad zurück.
     * Die Endung wird vom Aufrufer aus dem erkannten Dateityp bestimmt (ADR-008 Kapitel 7).
     */
    String store(MultipartFile file, String extension);
    /** Schreibt eine abgeleitete Datei (z. B. Bildvariante, ADR-021) unter dem angegebenen relativen Pfad. */
    void write(String relativePath, byte[] content);
    Resource load(String relativePath);
    void delete(String relativePath);
}
