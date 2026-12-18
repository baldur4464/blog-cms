package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.config.ThemeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * Entpackt ein Theme-ZIP in ein leeres Verzeichnis und prüft dabei die Regeln aus ADR-023
 * Kapitel 5: Pfade (Zip-Slip), erlaubte Endungen, Anzahl und entpackte Größe (ZIP-Bomben).
 *
 * <p>Liegt der Inhalt in genau einem Oberordner ({@code mein-theme/theme.json}), wird dieser
 * als Wurzel verwendet – so wie ZIP-Programme Ordner üblicherweise packen.
 *
 * <p>Symlinks: Java entpackt jeden Eintrag als normale Datei; ein Symlink-Eintrag wird damit
 * zu einer harmlosen Textdatei und kann nicht aus dem Verzeichnis herauszeigen.
 */
@Component
@RequiredArgsConstructor
public class ThemePackageReader {

    public static final String PACKAGE_INVALID = "THEME_PACKAGE_INVALID";
    public static final String FILE_FORBIDDEN = "THEME_FILE_FORBIDDEN";

    public static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "html", "js", "mjs", "css", "json", "map", "txt", "svg", "png", "jpg", "jpeg", "gif",
            "webp", "avif", "ico", "woff", "woff2", "ttf", "otf");

    private static final Pattern SAFE_SEGMENT = Pattern.compile("[A-Za-z0-9._@+~-]{1,255}");
    /** Von ZIP-Programmen erzeugter Ballast – wird übersprungen. */
    private static final Set<String> JUNK_FILES = Set.of(".DS_Store", "Thumbs.db", "desktop.ini");
    private static final int MAX_REPORTED = 10;

    private final ThemeProperties properties;

    /** Ergebnis: Wurzel des Themes innerhalb von {@code target} (mit {@code theme.json}). */
    public record Extracted(Path root, byte[] manifest, boolean hasScreenshot) {}

    /**
     * @return {@code null}, wenn Fehler gesammelt wurden; {@code target} ist dann teilweise befüllt
     *         und muss vom Aufrufer gelöscht werden.
     */
    public Extracted extract(InputStream zip, Path target, FieldViolations v) throws IOException {
        long maxBytes = properties.getMaxUnpackedSize().toBytes();
        long total = 0;
        int files = 0;
        int reported = 0;
        List<String> paths = new ArrayList<>();

        try (ZipInputStream in = new ZipInputStream(zip)) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory() || isJunk(name)) {
                    continue;
                }
                if (++files > properties.getMaxFiles()) {
                    v.add("file", PACKAGE_INVALID, "error.theme.tooManyFiles", properties.getMaxFiles());
                    return null;
                }
                String problem = checkPath(name);
                if (problem != null) {
                    if (reported++ < MAX_REPORTED) {
                        v.add("file", FILE_FORBIDDEN, problem, name);
                    }
                    continue;
                }
                Path file = target.resolve(name).normalize();
                if (!file.startsWith(target)) {   // doppelte Absicherung gegen Zip-Slip
                    v.add("file", FILE_FORBIDDEN, "error.theme.pathInvalid", name);
                    return null;
                }
                Files.createDirectories(file.getParent());
                try (OutputStream out = Files.newOutputStream(file)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = in.read(buffer)) > 0) {
                        total += read;
                        if (total > maxBytes) {
                            v.add("file", PACKAGE_INVALID, "error.theme.tooLargeUnpacked", properties.getMaxUnpackedSize().toMegabytes());
                            return null;
                        }
                        out.write(buffer, 0, read);
                    }
                }
                paths.add(name);
            }
        } catch (ZipException | IllegalArgumentException e) {
            // IllegalArgumentException: ungültig kodierte Dateinamen
            v.add("file", PACKAGE_INVALID, "error.theme.notAZip");
            return null;
        }

        if (!v.isEmpty()) {
            return null;
        }
        if (paths.isEmpty()) {
            v.add("file", PACKAGE_INVALID, "error.theme.notAZip");
            return null;
        }

        String prefix = rootPrefix(paths);
        if (prefix == null) {
            v.add("file", PACKAGE_INVALID, "error.theme.manifestMissing");
            return null;
        }
        for (String path : paths) {
            String relative = path.substring(prefix.length());
            boolean allowed = relative.equals("theme.json") || relative.equals("screenshot.png") || relative.startsWith("dist/");
            if (!allowed && reported++ < MAX_REPORTED) {
                v.add("file", FILE_FORBIDDEN, "error.theme.fileOutsideDist", path);
            }
        }
        if (!paths.contains(prefix + "dist/index.html")) {
            v.add("file", PACKAGE_INVALID, "error.theme.indexMissing");
        }
        if (!v.isEmpty()) {
            return null;
        }
        Path root = prefix.isEmpty() ? target : target.resolve(prefix).normalize();
        return new Extracted(root, Files.readAllBytes(root.resolve("theme.json")), paths.contains(prefix + "screenshot.png"));
    }

    /** {@code ""} bei {@code theme.json} im ZIP-Wurzelverzeichnis, {@code "ordner/"} bei einem Oberordner. */
    static String rootPrefix(List<String> paths) {
        if (paths.contains("theme.json")) {
            return "";
        }
        Set<String> tops = new HashSet<>();
        for (String p : paths) {
            int slash = p.indexOf('/');
            tops.add(slash < 0 ? p : p.substring(0, slash + 1));
        }
        if (tops.size() == 1) {
            String top = tops.iterator().next();
            if (top.endsWith("/") && paths.contains(top + "theme.json")) {
                return top;
            }
        }
        return null;
    }

    /**
     * Systemdateien, die Packprogramme mit einpacken: alles unter {@code __MACOSX/} sowie
     * {@code .DS_Store}, {@code Thumbs.db}, {@code desktop.ini} in beliebiger Tiefe.
     * Segmentweise statt per Regex, damit lange Namen kein Backtracking auslösen.
     */
    static boolean isJunk(String name) {
        String[] segments = name.split("/", -1);
        for (int i = 0; i < segments.length - 1; i++) {
            if (segments[i].equals("__MACOSX")) {
                return true;
            }
        }
        return JUNK_FILES.contains(segments[segments.length - 1]);
    }

    /** @return Message-Key des Problems oder {@code null}, wenn der Pfad zulässig ist. */
    static String checkPath(String name) {
        if (name.isEmpty() || name.length() > 500 || name.startsWith("/") || name.contains("\\") || name.contains(":")) {
            return "error.theme.pathInvalid";
        }
        for (String segment : name.split("/", -1)) {
            if (segment.equals("..") || segment.equals(".") || !SAFE_SEGMENT.matcher(segment).matches()) {
                return "error.theme.pathInvalid";
            }
        }
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (dot < name.lastIndexOf('/') || !ALLOWED_EXTENSIONS.contains(ext)) {
            return "error.theme.extensionForbidden";
        }
        return null;
    }
}
