package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocalStorageService implements StorageService {

    private final StorageProperties properties;
    private Path rootLocation;

    @PostConstruct
    public void init() throws IOException {
        rootLocation = Paths.get(properties.getLocation()).toAbsolutePath().normalize();
        Files.createDirectories(rootLocation);
    }

    @Override
    public String store(MultipartFile file, String extension) {
        LocalDate now = LocalDate.now();
        String relativePath = "media/%d/%02d/%s.%s"
                .formatted(now.getYear(), now.getMonthValue(), UUID.randomUUID(), extension);
        Path target = rootLocation.resolve(relativePath);
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException e) {
            throw BusinessException.of("error.media.storeFailed", e.getMessage());
        }
        return relativePath;
    }

    @Override
    public void write(String relativePath, byte[] content) {
        Path target = resolveInsideRoot(relativePath);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            throw BusinessException.of("error.media.storeFailed", e.getMessage());
        }
    }

    @Override
    public Resource load(String relativePath) {
        try {
            Path file = resolveInsideRoot(relativePath);
            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw BusinessException.of("error.media.fileNotFound", relativePath);
        } catch (MalformedURLException e) {
            throw BusinessException.of("error.media.invalidPath", relativePath);
        }
    }

    @Override
    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(resolveInsideRoot(relativePath));
        } catch (IOException e) {
            log.warn("Could not delete file: {}", relativePath, e);
        }
    }

    /** Verhindert Path-Traversal aus dem Storage-Verzeichnis heraus (ADR-008 Kapitel 7). */
    private Path resolveInsideRoot(String relativePath) {
        Path path = rootLocation.resolve(relativePath).normalize();
        if (!path.startsWith(rootLocation)) {
            throw BusinessException.of("error.media.invalidPath", relativePath);
        }
        return path;
    }
}
