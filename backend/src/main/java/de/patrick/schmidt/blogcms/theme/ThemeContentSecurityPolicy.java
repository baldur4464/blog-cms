package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.config.ThemeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Content-Security-Policy für HTML-Antworten von Themes (ADR-023 Kapitel 10).
 *
 * <p>Grundlage ist {@code 'self'}; Inline-Skripte im {@code index.html} (z. B. „Dark Mode vor
 * dem ersten Rendern") werden automatisch per SHA-256-Hash erlaubt, statt
 * {@code 'unsafe-inline'} für Skripte zu öffnen. Weitere Quellen je Direktive kommen aus
 * {@code app.themes.csp}.
 */
@Component
@RequiredArgsConstructor
public class ThemeContentSecurityPolicy {

    private static final Pattern INLINE_SCRIPT = Pattern.compile(
            "<script\\b(?![^>]*\\bsrc\\s*=)[^>]*>(.*?)</script>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

    /** Reihenfolge = Ausgabe-Reihenfolge. */
    private static final Map<String, List<String>> BASE = baseDirectives();

    private final ThemeProperties properties;

    private static Map<String, List<String>> baseDirectives() {
        Map<String, List<String>> d = new LinkedHashMap<>();
        d.put("default-src", List.of("'self'"));
        d.put("script-src", List.of("'self'"));
        // style-Attribute (z. B. React style={…}) brauchen 'unsafe-inline' – Styles führen keinen Code aus
        d.put("style-src", List.of("'self'", "'unsafe-inline'"));
        // Inhalte dürfen externe Bilder einbinden (Markdown, ADR-019)
        d.put("img-src", List.of("'self'", "data:", "blob:", "https:"));
        d.put("font-src", List.of("'self'", "data:"));
        d.put("connect-src", List.of("'self'"));
        d.put("media-src", List.of("'self'"));
        d.put("object-src", List.of("'none'"));
        d.put("base-uri", List.of("'self'"));
        d.put("form-action", List.of("'self'"));
        d.put("frame-ancestors", List.of("'self'"));
        return Collections.unmodifiableMap(d);
    }

    /** Policy für ein konkretes HTML-Dokument. */
    public String forHtml(String html) {
        Map<String, Set<String>> directives = new LinkedHashMap<>();
        BASE.forEach((k, v) -> directives.put(k, new LinkedHashSet<>(v)));
        properties.getCsp().forEach((k, v) -> directives
                .computeIfAbsent(k.toLowerCase(Locale.ROOT), x -> new LinkedHashSet<>())
                .addAll(v));
        directives.get("script-src").addAll(inlineScriptHashes(html));

        StringJoiner policy = new StringJoiner("; ");
        directives.forEach((k, v) -> policy.add(k + " " + String.join(" ", v)));
        return policy.toString();
    }

    static List<String> inlineScriptHashes(String html) {
        List<String> hashes = new ArrayList<>();
        // Der HTML-Parser normalisiert Zeilenenden zu LF, bevor der Browser den Hash bildet
        Matcher m = INLINE_SCRIPT.matcher(html.replace("\r\n", "\n").replace('\r', '\n'));
        while (m.find()) {
            String body = m.group(1);
            if (!body.isBlank()) {
                hashes.add("'sha256-" + Base64.getEncoder().encodeToString(sha256(body)) + "'");
            }
        }
        return hashes;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
