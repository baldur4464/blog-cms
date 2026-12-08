package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.Optional;
import java.util.UUID;

/**
 * Dateien installierter Themes unter {@code {storage}/themes/{id}/} (ADR-023 Kapitel 5).
 * Neue Versionen werden in ein Staging-Verzeichnis entpackt und erst nach erfolgreicher
 * Prüfung per Umbenennen ausgetauscht.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ThemeFileStore {

    private static final String STAGING_PREFIX = ".staging-";
    private static final String OLD_PREFIX = ".old-";

    private final StorageProperties storageProperties;
    private Path root;

    @PostConstruct
    void init() throws IOException {
        root = Paths.get(storageProperties.getLocation()).toAbsolutePath().normalize().resolve("themes");
        Files.createDirectories(root);
        // Reste abgebrochener Installationen entfernen
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(root, ".*")) {
            for (Path dir : dirs) {
                FileSystemUtils.deleteRecursively(dir);
            }
        }
    }

    /** Neues, leeres Verzeichnis für ein Upload; nach Gebrauch mit {@link #discard} entfernen. */
    public Path createStaging() throws IOException {
        return Files.createDirectory(root.resolve(STAGING_PREFIX + UUID.randomUUID()));
    }

    public void discard(Path staging) {
        try {
            FileSystemUtils.deleteRecursively(staging);
        } catch (IOException e) {
            log.warn("Could not delete theme staging directory {}", staging, e);
        }
    }

    /**
     * Ersetzt die Dateien von {@code id} durch den Inhalt von {@code source} (ein Verzeichnis
     * innerhalb eines Staging-Verzeichnisses).
     */
    public void install(String id, Path source) throws IOException {
        Path target = themeDir(id);
        Path old = root.resolve(OLD_PREFIX + UUID.randomUUID());
        if (Files.exists(target)) {
            move(target, old);
        }
        try {
            move(source, target);
        } catch (IOException e) {
            if (Files.exists(old)) {
                move(old, target);   // alte Version wiederherstellen
            }
            throw e;
        }
        FileSystemUtils.deleteRecursively(old);
    }

    public void delete(String id) {
        try {
            FileSystemUtils.deleteRecursively(themeDir(id));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Datei des Themes, sofern vorhanden und innerhalb des Theme-Verzeichnisses. */
    public Optional<Path> file(String id, String relativePath) {
        Path dir = themeDir(id);
        Path file = dir.resolve(relativePath).normalize();
        if (!file.startsWith(dir) || !Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(file);
    }

    /** Eine Theme-Datei aus {@code dist/}, also das, was unter {@code /themes/{id}/…} erreichbar ist. */
    public Optional<Path> distFile(String id, String relativePath) {
        return file(id, "dist/" + relativePath);
    }

    /** Vollständig installiert = {@code dist/index.html} vorhanden. */
    public boolean isIntact(String id) {
        return distFile(id, "index.html").isPresent();
    }

    private Path themeDir(String id) {
        if (!ThemeManifestValidator.ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid theme id: " + id);
        }
        return root.resolve(id);
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to);
        }
    }
}
