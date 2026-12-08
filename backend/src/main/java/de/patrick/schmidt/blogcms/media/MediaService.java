package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.common.exception.PayloadTooLargeException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.common.exception.UnsupportedMediaTypeException;
import de.patrick.schmidt.blogcms.config.StorageProperties;
import de.patrick.schmidt.blogcms.media.dto.MediaResponse;
import de.patrick.schmidt.blogcms.media.dto.MediaUsageResponse;
import de.patrick.schmidt.blogcms.media.dto.UpdateMediaRequest;
import de.patrick.schmidt.blogcms.user.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaService {

    private final MediaRepository mediaRepository;
    private final StorageService storageService;
    private final StorageProperties storageProperties;
    private final ImageProcessor imageProcessor;
    private final MediaUsageService mediaUsageService;
    private final TransactionTemplate transactionTemplate;

    @Transactional(readOnly = true)
    public PageResponse<MediaResponse> search(MediaSearch search, Pageable pageable) {
        return PageResponse.from(mediaRepository.findAll(search.toSpecification(), pageable), MediaResponse::from);
    }

    @Transactional(readOnly = true)
    public List<String> uploadMonths() {
        return mediaRepository.findUploadMonths();
    }

    @Transactional(readOnly = true)
    public MediaResponse findById(UUID id) {
        return MediaResponse.from(get(id));
    }

    @Transactional(readOnly = true)
    public List<MediaUsageResponse> usages(UUID id) {
        return mediaUsageService.findUsages(get(id));
    }

    @Transactional
    public MediaResponse upload(MultipartFile file, User uploader) {
        String mimeType = validate(file);
        String relativePath = storageService.store(file, MediaTypeDetector.extensionFor(mimeType));
        String filename = relativePath.substring(relativePath.lastIndexOf('/') + 1);

        ImageProcessor.Result image = imageProcessor.process(relativePath, mimeType);

        Media media = Media.builder()
                .filename(filename)
                .originalName(file.getOriginalFilename())
                .mimeType(mimeType)
                .size(file.getSize())
                .url("/" + relativePath)
                .uploadedBy(uploader)
                .title(defaultTitle(file.getOriginalFilename(), filename))
                .width(image.width())
                .height(image.height())
                .variants(new LinkedHashMap<>(image.variants()))
                .build();

        return MediaResponse.from(mediaRepository.save(media));
    }

    /** Metadaten ändern (ADR-021 Kapitel 6): {@code null} = unverändert, leer = leeren. */
    @Transactional
    public MediaResponse update(UUID id, UpdateMediaRequest request) {
        Media media = get(id);
        if (request.title() != null) {
            String title = request.title().strip();
            media.setTitle(title.isEmpty() ? defaultTitle(media.getOriginalName(), media.getFilename()) : title);
        }
        if (request.altText() != null) media.setAltText(blankToNull(request.altText()));
        if (request.caption() != null) media.setCaption(blankToNull(request.caption()));
        if (request.description() != null) media.setDescription(blankToNull(request.description()));
        return MediaResponse.from(mediaRepository.saveAndFlush(media));
    }

    /** Hard Delete von Datensatz, Original und Varianten (ADR-004 Patch 2, ADR-021 Kapitel 3); Cover-Verweise setzt die DB auf NULL. */
    @Transactional
    public void delete(UUID id) {
        Media media = get(id);
        mediaRepository.delete(media);
        mediaRepository.flush();
        imageProcessor.deleteVariants(media);
        storageService.delete(media.storagePath());
    }

    /**
     * Erzeugt Abmessungen und Varianten aller Bilder neu (ADR-021 Kapitel 3 „Bestand").
     * Jedes Bild läuft in einer eigenen Transaktion, damit ein Fehler nicht alles zurückrollt.
     *
     * @return Anzahl verarbeiteter Bilder
     */
    public int regenerateAll() {
        List<UUID> ids = mediaRepository.findImageIds();
        int done = 0;
        for (UUID id : ids) {
            try {
                transactionTemplate.executeWithoutResult(tx -> regenerate(get(id)));
                done++;
            } catch (RuntimeException e) {
                log.warn("Regenerating media {} failed: {}", id, e.toString());
            }
        }
        log.info("Regenerated variants for {}/{} images", done, ids.size());
        return done;
    }

    private void regenerate(Media media) {
        imageProcessor.deleteVariants(media);
        ImageProcessor.Result image = imageProcessor.process(media.storagePath(), media.getMimeType());
        media.setWidth(image.width());
        media.setHeight(image.height());
        media.setVariants(new LinkedHashMap<>(image.variants()));
        mediaRepository.save(media);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private Media get(UUID id) {
        return mediaRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("error.media.notFound", id));
    }

    /** Originalname ohne Endung, gekürzt auf die Spaltenlänge. */
    static String defaultTitle(String originalName, String fallback) {
        String name = originalName == null || originalName.isBlank() ? fallback : originalName.strip();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private static String blankToNull(String value) {
        String v = value.strip();
        return v.isEmpty() ? null : v;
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
