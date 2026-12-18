package de.patrick.schmidt.blogcms.site;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaRepository;
import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;
import de.patrick.schmidt.blogcms.site.dto.PublicSiteResponse;
import de.patrick.schmidt.blogcms.site.dto.SiteSettingsResponse;
import de.patrick.schmidt.blogcms.site.dto.UpdateSiteSettingsRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Site-Titel, Tagline und Logo (ADR-022). Gespeichert in {@code site_setting}; übersetzbare
 * Werte mit Locale-Suffix im Schlüssel, z. B. {@code site.title:de} (Kapitel 3).
 */
@Service
@RequiredArgsConstructor
public class SiteSettingsService {

    public static final String TITLE = "site.title";
    public static final String TAGLINE = "site.tagline";
    public static final String LOGO_MEDIA_ID = "site.logo_media_id";

    /** Titel, solange keiner gepflegt ist (ADR-022 Kapitel 2). */
    static final String DEFAULT_TITLE = "blog-cms";

    private static final String NAMESPACE = "site.";

    private final SiteSettingRepository repository;
    private final SiteSettingsValidator validator;
    private final MediaRepository mediaRepository;
    private final LocaleService localeService;

    // ── Admin ────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public SiteSettingsResponse getForAdmin() {
        Map<String, String> values = load();
        UUID logoId = parseUuid(values.get(LOGO_MEDIA_ID));
        return new SiteSettingsResponse(
                translations(values, TITLE),
                translations(values, TAGLINE),
                logoId,
                logo(logoId).orElse(null));
    }

    /** Ersetzt alle Einstellungen transaktional (ADR-022 Kapitel 4). */
    @Transactional
    public SiteSettingsResponse update(UpdateSiteSettingsRequest request) {
        FieldViolations violations = new FieldViolations();
        Map<String, String> title = validator.title(request.title(), violations);
        Map<String, String> tagline = validator.tagline(request.tagline(), violations);
        validateLogo(request.logoMediaId(), violations);
        violations.throwIfAny();

        Map<String, String> target = new HashMap<>();
        title.forEach((locale, value) -> target.put(key(TITLE, locale), value));
        tagline.forEach((locale, value) -> target.put(key(TAGLINE, locale), value));
        if (request.logoMediaId() != null) {
            target.put(LOGO_MEDIA_ID, request.logoMediaId().toString());
        }

        // Nur Schlüssel dieser ADR anfassen – andere Einstellungen im Namensraum bleiben erhalten
        List<String> obsolete = load().keySet().stream()
                .filter(SiteSettingsService::isManagedKey)
                .filter(k -> !target.containsKey(k))
                .toList();
        repository.deleteAllById(obsolete);
        target.forEach(this::set);

        return getForAdmin();
    }

    // ── Public ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PublicSiteResponse getPublic(String locale) {
        Map<String, String> values = load();
        String def = localeService.getDefaultLocale().toLanguageTag();
        String title = Optional.ofNullable(values.get(key(TITLE, locale)))
                .or(() -> Optional.ofNullable(values.get(key(TITLE, def))))
                .orElse(DEFAULT_TITLE);
        String tagline = Optional.ofNullable(values.get(key(TAGLINE, locale)))
                .orElse(values.get(key(TAGLINE, def)));
        return new PublicSiteResponse(
                locale,
                title,
                tagline,
                logo(parseUuid(values.get(LOGO_MEDIA_ID))).orElse(null),
                def,
                localeService.getSupportedLocales().stream().map(Locale::toLanguageTag).toList());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void validateLogo(UUID mediaId, FieldViolations violations) {
        if (mediaId == null) {
            return;
        }
        Optional<Media> media = mediaRepository.findById(mediaId);
        if (media.isEmpty()) {
            violations.add("logoMediaId", FieldViolations.NOT_FOUND, "error.field.referenceNotFound", mediaId);
        } else if (!isImage(media.get())) {
            violations.add("logoMediaId", FieldViolations.TYPE_MISMATCH, "error.site.logoNotImage");
        }
    }

    private Optional<PublicMediaResponse> logo(UUID mediaId) {
        return Optional.ofNullable(mediaId)
                .flatMap(mediaRepository::findById)
                .filter(SiteSettingsService::isImage)
                .map(PublicMediaResponse::from);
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

    /** Übersetzungen eines Schlüssels, sortiert nach Locale: {@code site.title:de → de}. */
    private static Map<String, String> translations(Map<String, String> values, String base) {
        String prefix = base + ":";
        return values.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix))
                .collect(Collectors.toMap(e -> e.getKey().substring(prefix.length()), Map.Entry::getValue,
                        (a, b) -> a, TreeMap::new));
    }

    static String key(String base, String locale) {
        return base + ":" + locale;
    }

    private static boolean isManagedKey(String key) {
        return key.equals(LOGO_MEDIA_ID) || key.startsWith(TITLE + ":") || key.startsWith(TAGLINE + ":");
    }

    private static boolean isImage(Media media) {
        return media.getMimeType() != null && media.getMimeType().startsWith("image/");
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
