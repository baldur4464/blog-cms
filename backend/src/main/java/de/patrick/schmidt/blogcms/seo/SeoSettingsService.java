package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.media.ImageReferences;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaRepository;
import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;
import de.patrick.schmidt.blogcms.seo.dto.SeoSettingsResponse;
import de.patrick.schmidt.blogcms.seo.dto.UpdateSeoSettingsRequest;
import de.patrick.schmidt.blogcms.site.SiteSetting;
import de.patrick.schmidt.blogcms.site.SiteSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * SEO-Einstellungen der Website (ADR-024 Kapitel 4). Gespeichert in {@code site_setting} im
 * Namensraum {@code seo.}; die Titel-Vorlage ist übersetzbar ({@code seo.title_template:de}).
 */
@Service
@RequiredArgsConstructor
public class SeoSettingsService {

    public static final String TITLE_TEMPLATE = "seo.title_template";
    public static final String DEFAULT_OG_IMAGE_ID = "seo.default_og_image_id";
    public static final String INDEXING_ENABLED = "seo.indexing_enabled";
    public static final String FEED_FULL_CONTENT = "seo.feed_full_content";
    public static final String ROBOTS_EXTRA = "seo.robots_extra";

    /** Platzhalter für den Seitentitel in der Vorlage. */
    public static final String PLACEHOLDER = "%s";

    static final int TITLE_TEMPLATE_MAX_LENGTH = 255;
    static final int ROBOTS_EXTRA_MAX_LENGTH = 2000;

    private static final String NAMESPACE = "seo.";

    private final SiteSettingRepository repository;
    private final MediaRepository mediaRepository;
    private final ImageReferences imageReferences;
    private final LocaleService localeService;

    /** Gültige Werte für SEO-Ausgaben (Head, Sitemap, Feeds, robots.txt). */
    public record Snapshot(
            Map<String, String> titleTemplates,
            UUID defaultOgImageId,
            boolean indexingEnabled,
            boolean feedFullContent,
            String robotsExtra
    ) {
        /** Vorlage der Sprache, sonst der Default-Locale, sonst {@code null}. */
        public String titleTemplate(String locale, String defaultLocale) {
            String template = titleTemplates.get(locale);
            return template != null ? template : titleTemplates.get(defaultLocale);
        }
    }

    @Transactional(readOnly = true)
    public Snapshot snapshot() {
        Map<String, String> values = load();
        return new Snapshot(
                templates(values),
                parseUuid(values.get(DEFAULT_OG_IMAGE_ID)),
                !"false".equals(values.get(INDEXING_ENABLED)),
                "true".equals(values.get(FEED_FULL_CONTENT)),
                values.get(ROBOTS_EXTRA));
    }

    @Transactional(readOnly = true)
    public SeoSettingsResponse getForAdmin() {
        Map<String, String> values = load();
        UUID imageId = parseUuid(values.get(DEFAULT_OG_IMAGE_ID));
        return new SeoSettingsResponse(
                templates(values),
                imageId,
                image(imageId).map(PublicMediaResponse::from).orElse(null),
                !"false".equals(values.get(INDEXING_ENABLED)),
                "true".equals(values.get(FEED_FULL_CONTENT)),
                values.get(ROBOTS_EXTRA));
    }

    /** Ersetzt alle SEO-Einstellungen transaktional. */
    @Transactional
    public SeoSettingsResponse update(UpdateSeoSettingsRequest request) {
        FieldViolations violations = new FieldViolations();
        Map<String, String> templates = validateTemplates(request.titleTemplate(), violations);
        imageReferences.resolve(request.defaultOgImageId(), "defaultOgImageId", violations);
        String robotsExtra = request.robotsExtra() == null ? "" : request.robotsExtra().strip();
        if (robotsExtra.length() > ROBOTS_EXTRA_MAX_LENGTH) {
            violations.add("robotsExtra", FieldViolations.SIZE, "error.field.size", 0, ROBOTS_EXTRA_MAX_LENGTH);
        }
        violations.throwIfAny();

        Map<String, String> target = new HashMap<>();
        templates.forEach((locale, value) -> target.put(TITLE_TEMPLATE + ":" + locale, value));
        if (request.defaultOgImageId() != null) {
            target.put(DEFAULT_OG_IMAGE_ID, request.defaultOgImageId().toString());
        }
        if (Boolean.FALSE.equals(request.indexingEnabled())) {
            target.put(INDEXING_ENABLED, "false");
        }
        if (Boolean.TRUE.equals(request.feedFullContent())) {
            target.put(FEED_FULL_CONTENT, "true");
        }
        if (!robotsExtra.isEmpty()) {
            target.put(ROBOTS_EXTRA, robotsExtra);
        }

        List<String> obsolete = load().keySet().stream().filter(k -> !target.containsKey(k)).toList();
        repository.deleteAllById(obsolete);
        target.forEach(this::set);
        return getForAdmin();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Map<String, String> validateTemplates(Map<String, String> raw, FieldViolations v) {
        Map<String, String> result = new TreeMap<>();
        if (raw == null) {
            return result;
        }
        new LinkedHashMap<>(raw).forEach((localeTag, value) -> {
            String field = "titleTemplate." + localeTag;
            Optional<Locale> locale = localeService.match(localeTag);
            if (locale.isEmpty()) {
                v.add(field, FieldViolations.ENUM_INVALID, "error.locale.unsupported", localeTag);
                return;
            }
            String trimmed = value == null ? "" : value.trim();
            if (trimmed.isEmpty()) {
                return;   // leer = Default-Vorlage
            }
            if (trimmed.length() > TITLE_TEMPLATE_MAX_LENGTH) {
                v.add(field, FieldViolations.SIZE, "error.field.size", 1, TITLE_TEMPLATE_MAX_LENGTH);
            } else if (!trimmed.contains(PLACEHOLDER)) {
                v.add(field, FieldViolations.PATTERN, "error.seo.titleTemplatePlaceholder");
            } else {
                result.put(locale.get().toLanguageTag(), trimmed);
            }
        });
        return result;
    }

    private Optional<Media> image(UUID id) {
        return Optional.ofNullable(id).flatMap(mediaRepository::findById).filter(ImageReferences::isImage);
    }

    private static Map<String, String> templates(Map<String, String> values) {
        String prefix = TITLE_TEMPLATE + ":";
        return values.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix))
                .collect(Collectors.toMap(e -> e.getKey().substring(prefix.length()), Map.Entry::getValue,
                        (a, b) -> a, TreeMap::new));
    }

    private Map<String, String> load() {
        return repository.findByKeyPrefix(NAMESPACE).stream()
                .collect(Collectors.toMap(SiteSetting::getKey, SiteSetting::getValue));
    }

    private void set(String key, String value) {
        SiteSetting setting = repository.findById(key)
                .orElseGet(() -> SiteSetting.builder().key(key).build());
        setting.setValue(value);
        repository.save(setting);
    }

    private static UUID parseUuid(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
