package de.patrick.schmidt.blogcms.seo;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Übersetzte Routen-Muster (ADR-024 Kapitel 3) in beide Richtungen: Inhalt → Pfad und
 * Pfad → Inhalt. Platzhalter sind {@code {locale}} und {@code {slug}}.
 * <p>
 * Beim Abgleich gewinnt das spezifischere Muster (mehr feste Zeichen), damit z. B.
 * {@code /de/blog} die Blog-Übersicht ist und nicht eine Seite mit Slug {@code blog}.
 * Ein abschließender Schrägstrich ist beim Abgleich egal.
 */
public final class RouteTemplates {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(locale|slug)}");
    private static final Pattern ANY_PLACEHOLDER = Pattern.compile("\\{[^}]*}");
    private static final String LOCALE_REGEX = "([A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*)";
    private static final String SLUG_REGEX = "([^/]+)";
    static final int MAX_LENGTH = 200;

    /** Pfad, der einem Muster entspricht; {@code locale} ist {@code null}, wenn das Muster keins enthält. */
    public record Match(RouteType type, String locale, String slug) {}

    private record Compiled(RouteType type, Pattern regex, int localeGroup, int slugGroup, int specificity) {}

    private final Map<RouteType, String> patterns;
    private final List<Compiled> compiled;

    private RouteTemplates(Map<RouteType, String> patterns) {
        this.patterns = Collections.unmodifiableMap(patterns);
        this.compiled = patterns.entrySet().stream()
                .map(e -> compile(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(Compiled::specificity).reversed()
                        .thenComparing(c -> c.type().ordinal()))
                .toList();
    }

    public static RouteTemplates defaults() {
        return of(Map.of(), problem -> { });
    }

    /**
     * Übernimmt gültige Einträge aus {@code declared}; unbekannte Schlüssel und ungültige
     * Muster werden an {@code onProblem} gemeldet und durch den Default ersetzt.
     */
    public static RouteTemplates of(Map<String, String> declared, java.util.function.Consumer<String> onProblem) {
        Map<RouteType, String> result = new EnumMap<>(RouteType.class);
        for (RouteType type : RouteType.values()) {
            result.put(type, type.defaultPattern());
        }
        if (declared != null) {
            declared.forEach((key, pattern) -> {
                Optional<RouteType> type = RouteType.ofKey(key);
                if (type.isEmpty()) {
                    onProblem.accept("unknown route '" + key + "'");
                    return;
                }
                problem(type.get(), pattern).ifPresentOrElse(
                        p -> onProblem.accept("route '" + key + "': " + p),
                        () -> result.put(type.get(), pattern));
            });
        }
        return new RouteTemplates(result);
    }

    /** Grund, warum ein Muster ungültig ist; leer = gültig. Gleiche Regeln wie im Manifest. */
    public static Optional<String> problem(RouteType type, String pattern) {
        if (pattern == null || !pattern.startsWith("/") || pattern.length() > MAX_LENGTH) {
            return Optional.of("path with leading '/' expected");
        }
        if (type.hasSlug() != pattern.contains("{slug}")) {
            return Optional.of(type.hasSlug() ? "must contain {slug}" : "must not contain {slug}");
        }
        Matcher any = ANY_PLACEHOLDER.matcher(pattern);
        Set<String> seen = new HashSet<>();
        while (any.find()) {
            if (!PLACEHOLDER.matcher(any.group()).matches()) {
                return Optional.of("unknown placeholder " + any.group());
            }
            if (!seen.add(any.group())) {
                return Optional.of("placeholder " + any.group() + " used twice");
            }
        }
        return Optional.empty();
    }

    public String pattern(RouteType type) {
        return patterns.get(type);
    }

    /** Alle Muster nach Schlüssel, z. B. für den Admin. */
    public Map<String, String> asMap() {
        Map<String, String> map = new LinkedHashMap<>();
        patterns.forEach((type, pattern) -> map.put(type.key(), pattern));
        return map;
    }

    /** Pfad für einen Inhalt; der Slug wird als Pfadsegment kodiert. */
    public String path(RouteType type, String locale, String slug) {
        String pattern = patterns.get(type);
        StringBuilder out = new StringBuilder();
        Matcher m = PLACEHOLDER.matcher(pattern);
        while (m.find()) {
            String value = m.group(1).equals("locale") ? locale : encodeSegment(slug == null ? "" : slug);
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** Ordnet einen Pfad (ohne Query) einem Muster zu; Locale und Slug sind dekodiert, aber ungeprüft. */
    public List<Match> matches(String path) {
        List<Match> result = new ArrayList<>();
        for (Compiled c : compiled) {
            Matcher m = c.regex().matcher(path);
            if (!m.matches()) {
                continue;
            }
            String locale = c.localeGroup() > 0 ? m.group(c.localeGroup()) : null;
            String slug = null;
            if (c.slugGroup() > 0) {
                slug = decodeSegment(m.group(c.slugGroup()));
                if (slug == null) {
                    continue;
                }
            }
            result.add(new Match(c.type(), locale, slug));
        }
        return result;
    }

    private static Compiled compile(RouteType type, String pattern) {
        String normalized = pattern.length() > 1 && pattern.endsWith("/")
                ? pattern.substring(0, pattern.length() - 1)
                : pattern;
        StringBuilder regex = new StringBuilder();
        int group = 0, localeGroup = 0, slugGroup = 0, literal = 0, last = 0;
        Matcher m = PLACEHOLDER.matcher(normalized);
        while (m.find()) {
            String text = normalized.substring(last, m.start());
            regex.append(Pattern.quote(text));
            literal += text.length();
            group++;
            if (m.group(1).equals("locale")) {
                regex.append(LOCALE_REGEX);
                localeGroup = group;
            } else {
                regex.append(SLUG_REGEX);
                slugGroup = group;
            }
            last = m.end();
        }
        String tail = normalized.substring(last);
        literal += tail.length();
        if (tail.equals("/")) {
            regex.append("/?");          // Muster "/" (Startseite ohne Locale)
        } else {
            regex.append(Pattern.quote(tail)).append("/?");
        }
        return new Compiled(type, Pattern.compile(regex.toString()), localeGroup, slugGroup, literal);
    }

    private static String encodeSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String decodeSegment(String value) {
        try {
            String decoded = URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
            return decoded.isBlank() || decoded.contains("/") ? null : decoded;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof RouteTemplates other && patterns.equals(other.patterns);
    }

    @Override
    public int hashCode() {
        return patterns.hashCode();
    }
}
