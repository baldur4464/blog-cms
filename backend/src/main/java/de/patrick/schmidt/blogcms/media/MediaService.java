package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.common.exception.PayloadTooLargeException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.common.exception.UnsupportedMediaTypeException;
import de.patrick.schmidt.blogcms.config.StorageProperties;
import de.patrick.schmidt.blogcms.media.dto.MediaResponse;
import de.patrick.schmidt.blogcms.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MediaService {

    private final MediaRepository mediaRepository;
    private final StorageService storageService;
    private final StorageProperties storageProperties;

    @Transactional(readOnly = true)
    public PageResponse<MediaResponse> findAll(Pageable pageable) {
        return PageResponse.from(mediaRepository.findAll(pageable), MediaResponse::from);
    }

    @Transactional(readOnly = true)
    public MediaResponse findById(UUID id) {
        return mediaRepository.findById(id)
                .map(MediaResponse::from)
                .orElseThrow(() -> ResourceNotFoundException.of("error.media.notFound", id));
    }

    @Transactional
    public MediaResponse upload(MultipartFile file, User uploader) {
        String mimeType = validate(file);
        String relativePath = storageService.store(file, MediaTypeDetector.extensionFor(mimeType));
        String filename = relativePath.substring(relativePath.lastIndexOf('/') + 1);

        Media media = Media.builder()
                .filename(filename)
                .originalName(file.getOriginalFilename())
                .mimeType(mimeType)
                .size(file.getSize())
                .url("/" + relativePath)
                .uploadedBy(uploader)
                .build();

        return MediaResponse.from(mediaRepository.save(media));
    }

    /** Hard Delete von Datensatz und Datei (ADR-004 Patch 2); Cover-Verweise setzt die DB auf NULL. */
    @Transactional
    public void delete(UUID id) {
        Media media = mediaRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("error.media.notFound", id));
        mediaRepository.delete(media);
        mediaRepository.flush();
        // url = "/" + relativer Storage-Pfad (siehe upload)
        storageService.delete(media.getUrl().substring(1));
    }

    /**
     * Prüft Größe und tatsächlichen Dateityp (ADR-008 Kapitel 7).
     *
     * @return der anhand der Signatur erkannte MIME-Type
     */
    private String validate(MultipartFile file) {
        if (file.isEmpty()) {
            throw BusinessException.of("error.media.emptyFile");
        }
        if (file.getSize() > storageProperties.getMaxFileSize().toBytes()) {
            throw PayloadTooLargeException.of("error.media.tooLarge", storageProperties.getMaxFileSize().toMegabytes());
        }
        return MediaTypeDetector.detect(readHeader(file))
                .filter(storageProperties.getAllowedTypes()::contains)
                .orElseThrow(() -> UnsupportedMediaTypeException.of("error.media.typeNotAllowed", file.getContentType()));
    }

    private byte[] readHeader(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(MediaTypeDetector.HEADER_LENGTH);
        } catch (IOException e) {
            throw BusinessException.of("error.media.storeFailed", e.getMessage());
        }
    }
}
