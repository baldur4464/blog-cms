package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.config.ThemeProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class ThemePackageReaderTest {

    @TempDir
    Path target;

    private final ThemeProperties properties = new ThemeProperties();
    private final ThemePackageReader reader = new ThemePackageReader(properties);

    private static byte[] zip(Map<String, String> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static Map<String, String> valid(String prefix) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(prefix + "theme.json", "{\"id\":\"x\"}");
        m.put(prefix + "screenshot.png", "png");
        m.put(prefix + "dist/index.html", "<html></html>");
        m.put(prefix + "dist/assets/index-abc.js", "console.log(1)");
        return m;
    }

    private ThemePackageReader.Extracted extract(Map<String, String> entries, FieldViolations v) throws IOException {
        return reader.extract(new ByteArrayInputStream(zip(entries)), target, v);
    }

    @Test
    void extractsValidPackage() throws IOException {
        FieldViolations v = new FieldViolations();
        ThemePackageReader.Extracted result = extract(valid(""), v);

        assertThat(v.list()).isEmpty();
        assertThat(result.root()).isEqualTo(target);
        assertThat(result.hasScreenshot()).isTrue();
        assertThat(new String(result.manifest(), StandardCharsets.UTF_8)).contains("\"id\"");
        assertThat(Files.readString(target.resolve("dist/assets/index-abc.js"))).isEqualTo("console.log(1)");
    }

    @Test
    void singleTopLevelFolderBecomesRootAndJunkIsSkipped() throws IOException {
        Map<String, String> entries = valid("my-theme/");
        entries.put("__MACOSX/my-theme/._theme.json", "junk");
        entries.put("my-theme/.DS_Store", "junk");

        FieldViolations v = new FieldViolations();
        ThemePackageReader.Extracted result = extract(entries, v);

        assertThat(v.list()).isEmpty();
        assertThat(result.root()).isEqualTo(target.resolve("my-theme"));
    }

    @Test
    void rejectsPathTraversalAndForbiddenFiles() throws IOException {
        Map<String, String> entries = valid("");
        entries.put("../evil.js", "x");
        entries.put("dist/shell.php", "x");
        entries.put("README.md", "x");
        entries.put("dist/a\\b.js", "x");

        FieldViolations v = new FieldViolations();
        assertThat(extract(entries, v)).isNull();
        assertThat(v.list())
                .extracting(ValidationException.Violation::code)
                .containsOnly(ThemePackageReader.FILE_FORBIDDEN)
                .hasSize(4);
        assertThat(target.getParent().resolve("evil.js")).doesNotExist();
    }

    @Test
    void requiresManifestAndIndex() throws IOException {
        FieldViolations v = new FieldViolations();
        assertThat(extract(Map.of("dist/index.html", "x"), v)).isNull();
        assertThat(v.list()).extracting(ValidationException.Violation::messageKey).containsExactly("error.theme.manifestMissing");

        FieldViolations v2 = new FieldViolations();
        assertThat(reader.extract(new ByteArrayInputStream(zip(Map.of("theme.json", "{}", "dist/app.js", "x"))),
                Files.createDirectory(target.resolve("b")), v2)).isNull();
        assertThat(v2.list()).extracting(ValidationException.Violation::messageKey).containsExactly("error.theme.indexMissing");
    }

    @Test
    void stopsZipBombs() throws IOException {
        properties.setMaxUnpackedSize(DataSize.ofBytes(1000));
        Map<String, String> entries = valid("");
        entries.put("dist/big.js", "a".repeat(5000));

        FieldViolations v = new FieldViolations();
        assertThat(extract(entries, v)).isNull();
        assertThat(v.list()).extracting(ValidationException.Violation::messageKey).containsExactly("error.theme.tooLargeUnpacked");
    }

    @Test
    void rejectsNonZip() throws IOException {
        FieldViolations v = new FieldViolations();
        assertThat(reader.extract(new ByteArrayInputStream("not a zip".getBytes()), target, v)).isNull();
        assertThat(v.list()).extracting(ValidationException.Violation::messageKey).containsExactly("error.theme.notAZip");
    }

    @Test
    void checkPathRules() {
        assertThat(ThemePackageReader.checkPath("dist/assets/index-AbC_1.js")).isNull();
        assertThat(ThemePackageReader.checkPath("/etc/passwd.txt")).isNotNull();
        assertThat(ThemePackageReader.checkPath("C:/x.js")).isNotNull();
        assertThat(ThemePackageReader.checkPath("dist/./x.js")).isNotNull();
        assertThat(ThemePackageReader.checkPath("dist/.htaccess")).isNotNull();
        assertThat(ThemePackageReader.checkPath("dist/LICENSE")).isNotNull();
    }

    @Test
    void recognisesJunkFiles() {
        assertThat(ThemePackageReader.isJunk("__MACOSX/my-theme/._theme.json")).isTrue();
        assertThat(ThemePackageReader.isJunk("my-theme/__MACOSX/x")).isTrue();
        assertThat(ThemePackageReader.isJunk(".DS_Store")).isTrue();
        assertThat(ThemePackageReader.isJunk("my-theme/dist/Thumbs.db")).isTrue();
        assertThat(ThemePackageReader.isJunk("my-theme/desktop.ini")).isTrue();
        assertThat(ThemePackageReader.isJunk("my-theme/dist/index.html")).isFalse();
        assertThat(ThemePackageReader.isJunk("my-theme/__MACOSX")).isFalse();
        assertThat(ThemePackageReader.isJunk("my-theme/x.DS_Store")).isFalse();
        assertThat(ThemePackageReader.isJunk("__MACOSX/".repeat(20_000) + "x")).isTrue();
        assertThat(ThemePackageReader.isJunk("a/".repeat(50_000) + "x")).isFalse();
    }
}
