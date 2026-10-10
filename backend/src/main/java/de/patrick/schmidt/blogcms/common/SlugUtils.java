package de.patrick.schmidt.blogcms.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

/** Slug-Normalisierung nach ADR-011 (inkl. Patch). */
public final class SlugUtils {

    /** Platz, der für das Kollisions-Suffix ("-2", "-3", …) frei bleibt. */
    private static final int SUFFIX_RESERVE = 10;

    private SlugUtils() {}

    public static String toSlug(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }

        String result = input.trim().toLowerCase(Locale.ROOT);

        // German umlaut transliteration (ADR-011)
        result = result
                .replace("ä", "ae")
                .replace("ö", "oe")
                .replace("ü", "ue")
                .replace("ß", "ss");

        // Remove remaining diacritics via Unicode NFD decomposition
        result = Normalizer.normalize(result, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");

        // Replace all non-alphanumeric characters with hyphens
        result = result
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");

        return result;
    }

    /**
     * Slug für eine Ressource: normalisiert und auf die Spaltenlänge gekürzt (abzüglich
     * Platz für das Kollisions-Suffix). Ist das Ergebnis leer, wird {@code {prefix}-{erste 8
     * Zeichen der ID}} verwendet (ADR-011 Kapitel 5).
     */
    public static String toSlugOrFallback(String input, String prefix, UUID id, int maxLength) {
        String slug = truncate(toSlug(input), maxLength - SUFFIX_RESERVE);
        return slug.isEmpty() ? prefix + "-" + id.toString().substring(0, 8) : slug;
    }

    /** Explizit gesetzter Slug: gleiche Normalisierung, leeres Ergebnis bleibt leer (Aufrufer lehnt ab). */
    public static String normalizeExplicit(String input, int maxLength) {
        return truncate(toSlug(input), maxLength - SUFFIX_RESERVE);
    }

    private static String truncate(String slug, int max) {
        if (slug.length() <= max) {
            return slug;
        }
        return slug.substring(0, max).replaceAll("-+$", "");
    }
}
