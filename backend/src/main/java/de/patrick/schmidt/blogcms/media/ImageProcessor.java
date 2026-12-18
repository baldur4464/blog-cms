package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Liest Abmessungen von Bildern und erzeugt die konfigurierten Bildgrößen (ADR-021 Kapitel 3).
 * <p>
 * Fehler werden protokolliert und führen nie zum Abbruch: Das Original bleibt in jedem Fall nutzbar.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImageProcessor {

    static final float JPEG_QUALITY = 0.85f;

    private final StorageService storageService;
    private final StorageProperties properties;

    /** Abmessungen und erzeugte Varianten; Felder {@code null} bzw. leer, wenn nicht ermittelbar. */
    public record Result(Integer width, Integer height, Map<String, MediaVariant> variants) {
        static final Result EMPTY = new Result(null, null, Map.of());
    }

    @PostConstruct
    void registerPlugins() {
        // TwelveMonkeys (WebP, CMYK-JPEG) per SPI registrieren – im Fat-JAR nicht automatisch sichtbar
        ImageIO.scanForPlugins();
    }

    public Result process(String storagePath, String mimeType) {
        if (mimeType == null || !mimeType.startsWith("image/")) {
            return Result.EMPTY;
        }
        try {
            byte[] bytes;
            try (InputStream in = storageService.load(storagePath).getInputStream()) {
                bytes = in.readAllBytes();
            }
            return process(bytes, storagePath, mimeType);
        } catch (Exception | OutOfMemoryError e) {
            log.warn("Image processing failed for {}: {}", storagePath, e.toString());
            return Result.EMPTY;
        }
    }

    Result process(byte[] bytes, String storagePath, String mimeType) throws IOException {
        Dimension dim = readDimensions(bytes);
        if (dim == null) {
            log.warn("Could not read image dimensions for {}", storagePath);
            return Result.EMPTY;
        }
        if ((long) dim.width * dim.height > properties.getMaxImagePixels()) {
            log.warn("Image {} has {}x{} px, exceeding the limit – no variants", storagePath, dim.width, dim.height);
            return new Result(dim.width, dim.height, Map.of());
        }
        if ("image/gif".equals(mimeType)) {
            // Animationen erhalten: keine Varianten
            return new Result(dim.width, dim.height, Map.of());
        }

        // Thumbnailator wendet beim Lesen die EXIF-Orientierung an
        BufferedImage image = Thumbnails.of(new ByteArrayInputStream(bytes)).scale(1.0).asBufferedImage();
        int width = image.getWidth();
        int height = image.getHeight();
        String format = outputFormat(mimeType, image);

        Map<String, MediaVariant> variants = new LinkedHashMap<>();
        properties.getImageSizes().entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(size -> {
                    int max = size.getValue();
                    if (width <= max && height <= max) {
                        return; // kein Upscaling
                    }
                    try {
                        BufferedImage scaled = Thumbnails.of(image).size(max, max).keepAspectRatio(true).asBufferedImage();
                        byte[] encoded = encode(scaled, format);
                        String path = variantPath(storagePath, size.getKey(), format);
                        storageService.write(path, encoded);
                        variants.put(size.getKey(),
                                new MediaVariant("/" + path, scaled.getWidth(), scaled.getHeight(), encoded.length));
                    } catch (IOException e) {
                        log.warn("Could not create variant {} for {}: {}", size.getKey(), storagePath, e.toString());
                    }
                });
        return new Result(width, height, variants);
    }

    /** Entfernt die Dateien aller Varianten eines Mediums. */
    public void deleteVariants(Media media) {
        media.getVariants().values().forEach(v -> storageService.delete(v.url().substring(1)));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    /** {@code media/2026/12/<uuid>.jpg} → {@code media/2026/12/<uuid>-medium.jpg} */
    static String variantPath(String storagePath, String sizeName, String extension) {
        int dot = storagePath.lastIndexOf('.');
        int slash = storagePath.lastIndexOf('/');
        String base = dot > slash ? storagePath.substring(0, dot) : storagePath;
        return base + "-" + sizeName + "." + extension;
    }

    /** JPEG → JPEG, PNG → PNG, WebP → PNG bei Transparenz, sonst JPEG (ADR-021 Kapitel 3 „Formate"). */
    static String outputFormat(String mimeType, BufferedImage image) {
        return switch (mimeType) {
            case "image/png" -> "png";
            case "image/webp" -> image.getColorModel().hasAlpha() ? "png" : "jpg";
            default -> "jpg";
        };
    }

    /** Liest nur den Header, ohne das Bild zu dekodieren. */
    static Dimension readDimensions(byte[] bytes) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (in == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return new Dimension(reader.getWidth(0), reader.getHeight(0));
            } finally {
                reader.dispose();
            }
        }
    }

    static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if ("png".equals(format)) {
            if (!ImageIO.write(image, "png", out)) {
                throw new IOException("No PNG writer available");
            }
            return out.toByteArray();
        }
        BufferedImage rgb = toRgb(image);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(rgb, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /** JPEG kennt keinen Alphakanal: auf weißen Hintergrund zeichnen. */
    private static BufferedImage toRgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB || image.getType() == BufferedImage.TYPE_3BYTE_BGR) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.drawImage(image, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }
}
