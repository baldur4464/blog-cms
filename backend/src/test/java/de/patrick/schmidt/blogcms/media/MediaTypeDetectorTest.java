package de.patrick.schmidt.blogcms.media;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaTypeDetectorTest {

    @Test
    void detectsSupportedSignatures() {
        assertThat(MediaTypeDetector.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0))).contains("image/jpeg");
        assertThat(MediaTypeDetector.detect(bytes(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'))).contains("image/png");
        assertThat(MediaTypeDetector.detect(ascii("GIF89a..."))).contains("image/gif");
        assertThat(MediaTypeDetector.detect(ascii("GIF87a..."))).contains("image/gif");
        assertThat(MediaTypeDetector.detect(ascii("RIFF\0\0\0\0WEBPVP8 "))).contains("image/webp");
        assertThat(MediaTypeDetector.detect(ascii("%PDF-1.7"))).contains("application/pdf");
    }

    @Test
    void rejectsHtmlAndUnknownContent() {
        assertThat(MediaTypeDetector.detect(ascii("<script>alert(1)</script>"))).isEmpty();
        assertThat(MediaTypeDetector.detect(ascii("<svg xmlns="))).isEmpty();
        assertThat(MediaTypeDetector.detect(ascii("RIFF\0\0\0\0WAVE"))).isEmpty();
    }

    @Test
    void handlesTooShortInput() {
        assertThat(MediaTypeDetector.detect(new byte[0])).isEmpty();
        assertThat(MediaTypeDetector.detect(bytes(0xFF, 0xD8))).isEmpty();
        assertThat(MediaTypeDetector.detect(ascii("RIFF\0\0\0\0WE"))).isEmpty();
    }

    @Test
    void extensionComesFromDetectedType() {
        assertThat(MediaTypeDetector.extensionFor("image/jpeg")).isEqualTo("jpg");
        assertThat(MediaTypeDetector.extensionFor("application/pdf")).isEqualTo("pdf");
        assertThatThrownBy(() -> MediaTypeDetector.extensionFor("text/html"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }
}
