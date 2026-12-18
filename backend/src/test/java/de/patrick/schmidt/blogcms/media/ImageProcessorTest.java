package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.config.StorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ImageProcessorTest {

    private final InMemoryStorage storage = new InMemoryStorage();
    private ImageProcessor processor;

    @BeforeEach
    void setUp() {
        StorageProperties props = new StorageProperties();
        props.setImageSizes(new LinkedHashMap<>(Map.of("thumbnail", 400, "medium", 800, "large", 1600)));
        processor = new ImageProcessor(storage, props);
        processor.registerPlugins();
    }

    @Test
    void createsOnlySmallerVariantsAndKeepsAspectRatio() throws IOException {
        storage.files.put("media/2026/12/abc.jpg", image(1000, 500, BufferedImage.TYPE_INT_RGB, "jpg"));

        ImageProcessor.Result result = processor.process("media/2026/12/abc.jpg", "image/jpeg");

        assertThat(result.width()).isEqualTo(1000);
        assertThat(result.height()).isEqualTo(500);
        assertThat(result.variants()).containsOnlyKeys("thumbnail", "medium");
        MediaVariant thumb = result.variants().get("thumbnail");
        assertThat(thumb.url()).isEqualTo("/media/2026/12/abc-thumbnail.jpg");
        assertThat(thumb.width()).isEqualTo(400);
        assertThat(thumb.height()).isEqualTo(200);
        assertThat(result.variants().get("medium").width()).isEqualTo(800);

        byte[] stored = storage.files.get("media/2026/12/abc-thumbnail.jpg");
        assertThat(stored).isNotNull();
        assertThat(thumb.size()).isEqualTo(stored.length);
        assertThat(ImageIO.read(new ByteArrayInputStream(stored)).getWidth()).isEqualTo(400);
    }

    @Test
    void pngStaysPng() throws IOException {
        storage.files.put("media/a.png", image(900, 900, BufferedImage.TYPE_INT_ARGB, "png"));

        ImageProcessor.Result result = processor.process("media/a.png", "image/png");

        assertThat(result.variants().get("thumbnail").url()).isEqualTo("/media/a-thumbnail.png");
        assertThat(result.variants().get("medium").url()).isEqualTo("/media/a-medium.png");
    }

    @Test
    void smallImageGetsDimensionsButNoVariants() throws IOException {
        storage.files.put("media/s.png", image(120, 80, BufferedImage.TYPE_INT_RGB, "png"));

        ImageProcessor.Result result = processor.process("media/s.png", "image/png");

        assertThat(result.width()).isEqualTo(120);
        assertThat(result.height()).isEqualTo(80);
        assertThat(result.variants()).isEmpty();
    }

    @Test
    void gifGetsDimensionsButNoVariants() throws IOException {
        storage.files.put("media/g.gif", image(1200, 600, BufferedImage.TYPE_INT_RGB, "gif"));

        ImageProcessor.Result result = processor.process("media/g.gif", "image/gif");

        assertThat(result.width()).isEqualTo(1200);
        assertThat(result.variants()).isEmpty();
        assertThat(storage.files).containsOnlyKeys("media/g.gif");
    }

    @Test
    void tooManyPixelsSkipsVariants() throws IOException {
        StorageProperties props = new StorageProperties();
        props.setImageSizes(Map.of("thumbnail", 400));
        props.setMaxImagePixels(1000);
        ImageProcessor limited = new ImageProcessor(storage, props);
        storage.files.put("media/big.jpg", image(500, 500, BufferedImage.TYPE_INT_RGB, "jpg"));

        ImageProcessor.Result result = limited.process("media/big.jpg", "image/jpeg");

        assertThat(result.width()).isEqualTo(500);
        assertThat(result.variants()).isEmpty();
    }

    @Test
    void brokenImageAndNonImagesYieldEmptyResult() {
        storage.files.put("media/broken.jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2});
        storage.files.put("media/doc.pdf", "%PDF-1.7".getBytes());

        assertThat(processor.process("media/broken.jpg", "image/jpeg")).isEqualTo(ImageProcessor.Result.EMPTY);
        assertThat(processor.process("media/doc.pdf", "application/pdf")).isEqualTo(ImageProcessor.Result.EMPTY);
    }

    @Test
    void webpOutputFormatDependsOnAlpha() {
        assertThat(ImageProcessor.outputFormat("image/webp", new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB))).isEqualTo("png");
        assertThat(ImageProcessor.outputFormat("image/webp", new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB))).isEqualTo("jpg");
        assertThat(ImageProcessor.outputFormat("image/jpeg", new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB))).isEqualTo("jpg");
    }

    @Test
    void variantPathKeepsDirectory() {
        assertThat(ImageProcessor.variantPath("media/2026/12/x.webp", "large", "jpg")).isEqualTo("media/2026/12/x-large.jpg");
    }

    @Test
    void deleteVariantsRemovesFiles() {
        storage.files.put("media/v-thumbnail.jpg", new byte[1]);
        Media media = Media.builder()
                .variants(new LinkedHashMap<>(Map.of("thumbnail", new MediaVariant("/media/v-thumbnail.jpg", 1, 1, 1))))
                .build();

        processor.deleteVariants(media);

        assertThat(storage.files).isEmpty();
    }

    private static byte[] image(int width, int height, int type, String format) throws IOException {
        BufferedImage img = new BufferedImage(width, height, type);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static final class InMemoryStorage implements StorageService {
        final Map<String, byte[]> files = new HashMap<>();

        @Override
        public String store(MultipartFile file, String extension) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void write(String relativePath, byte[] content) {
            files.put(relativePath, content);
        }

        @Override
        public Resource load(String relativePath) {
            return new ByteArrayResource(files.get(relativePath));
        }

        @Override
        public void delete(String relativePath) {
            files.remove(relativePath);
        }
    }
}
