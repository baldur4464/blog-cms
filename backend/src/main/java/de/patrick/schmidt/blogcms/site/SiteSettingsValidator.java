package de.patrick.schmidt.blogcms.site;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Validiert und normalisiert übersetzbare Site-Einstellungen (ADR-022 Kapitel 2 und 4):
 * Locale-Tags auf Supported-Locales, Werte getrimmt, leere Übersetzungen entfernt.
 */
@Component
@RequiredArgsConstructor
public class SiteSettingsValidator {

    static final int TITLE_MAX_LENGTH = 100;
    static final int TAGLINE_MAX_LENGTH = 255;

    private final LocaleService localeService;

    public Map<String, String> title(Map<String, String> raw, FieldViolations violations) {
        Map<String, String> result = translations(raw, "title", TITLE_MAX_LENGTH, violations);
        String def = localeService.getDefaultLocale().toLanguageTag();
        if (!result.containsKey(def)) {
            violations.add("title." + def, FieldViolations.NOT_BLANK, "error.site.defaultTitleRequired", def);
        }
        return result;
    }

    public Map<String, String> tagline(Map<String, String> raw, FieldViolations violations) {
        return translations(raw, "tagline", TAGLINE_MAX_LENGTH, violations);
    }

    private Map<String, String> translations(Map<String, String> raw, String field, int maxLength, FieldViolations v) {
        Map<String, String> result = new TreeMap<>();
        if (raw == null) {
            return result;
        }
        new LinkedHashMap<>(raw).forEach((localeTag, value) -> {
            Optional<Locale> locale = localeService.match(localeTag);
            if (locale.isEmpty()) {
                v.add(field + "." + localeTag, FieldViolations.ENUM_INVALID, "error.locale.unsupported", localeTag);
                return;
            }
            String trimmed = value == null ? "" : value.trim();
            if (trimmed.isEmpty()) {
                return;   // leere Übersetzung = entfernen
            }
            if (trimmed.length() > maxLength) {
                v.add(field + "." + localeTag, FieldViolations.SIZE, "error.field.size", 1, maxLength);
                return;
            }
            result.put(locale.get().toLanguageTag(), trimmed);
        });
        return result;
    }
}
