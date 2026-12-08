package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.common.exception.ConflictException;
import de.patrick.schmidt.blogcms.common.exception.PayloadTooLargeException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.config.ThemeProperties;
import de.patrick.schmidt.blogcms.site.SiteSettingService;
import de.patrick.schmidt.blogcms.theme.dto.ThemeCompatibilityResponse;
import de.patrick.schmidt.blogcms.theme.dto.ThemeResponse;
import de.patrick.schmidt.blogcms.user.User;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

/** Installation, Aktivierung und Auswahl von Themes (ADR-023 Kapitel 5–8). */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThemeService {

    /** Aktives Theme in {@code site_setting} (ADR-023 Kapitel 8). */
    public static final String ACTIVE_KEY = "theme.active";

    private final ThemeRepository themeRepository;
    private final ThemeFileStore fileStore;
    private final ThemePackageReader packageReader;
    private final ThemeManifestValidator manifestValidator;
    private final SiteSettingService siteSettingService;
    private final SiteProperties siteProperties;
    private final ThemeProperties themeProperties;
    private final EntityManager entityManager;

    // ── Lesen ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<ThemeResponse> list() {
        requireThemed();
        String active = effectiveTheme().map(Theme::getId).orElse(null);
        return themeRepository.findAllByOrderByNameAsc().stream()
                .map(t -> toResponse(t, active))
                .toList();
    }

    @Transactional(readOnly = true)
    public ThemeResponse get(String id) {
        requireThemed();
        return toResponse(require(id), effectiveTheme().map(Theme::getId).orElse(null));
    }

    @Transactional(readOnly = true)
    public Path screenshot(String id) {
        requireThemed();
        require(id);
        return fileStore.file(id, "screenshot.png")
                .orElseThrow(() -> ResourceNotFoundException.of("error.theme.screenshotMissing", id));
    }

    /**
     * Theme, das ausgeliefert wird: das aktive, sonst das Fallback-Theme (ADR-023 Kapitel 6),
     * jeweils nur mit vollständigen Dateien.
     */
    @Transactional(readOnly = true)
    public Optional<Theme> effectiveTheme() {
        return siteSettingService.get(ACTIVE_KEY)
                .flatMap(themeRepository::findById)
                .filter(t -> fileStore.isIntact(t.getId()))
                .or(() -> themeRepository.findById(themeProperties.getFallbackTheme())
                        .filter(t -> fileStore.isIntact(t.getId())));
    }

    public ThemeManifest manifest(Theme theme) {
        return ThemeManifestValidator.read(theme.getManifest());
    }

    @Transactional(readOnly = true)
    public ThemeCompatibilityResponse compatibility(String id) {
        requireThemed();
        ThemeManifest manifest = manifest(require(id));

        @SuppressWarnings("unchecked")
        List<Object[]> sectionRows = entityManager.createNativeQuery("""
                SELECT s.value ->> 'type', COUNT(DISTINCT p.id)
                FROM pages p CROSS JOIN LATERAL jsonb_array_elements(p.sections) AS s(value)
                WHERE p.status = 'PUBLISHED'
                GROUP BY 1 ORDER BY 1
                """).getResultList();
        List<ThemeCompatibilityResponse.SectionTypeUsage> sections = sectionRows.stream()
                .filter(r -> r[0] != null && !manifest.sectionTypes().contains((String) r[0]))
                .map(r -> new ThemeCompatibilityResponse.SectionTypeUsage((String) r[0], ((Number) r[1]).longValue()))
                .toList();

        List<Object[]> menuRows = entityManager.createQuery(
                "SELECT m.location, COUNT(m) FROM MenuItem m GROUP BY m.location ORDER BY m.location", Object[].class)
                .getResultList();
        List<String> locations = manifest.menuLocationKeys();
        List<ThemeCompatibilityResponse.MenuLocationUsage> menus = menuRows.stream()
                .filter(r -> !locations.contains((String) r[0]))
                .map(r -> new ThemeCompatibilityResponse.MenuLocationUsage((String) r[0], ((Number) r[1]).longValue()))
                .toList();

        return new ThemeCompatibilityResponse(id, sections, menus);
    }

    // ── Schreiben ───────────────────────────────────────────────────────────

    /** Upload durch einen ADMIN: Installation oder Update (ADR-023 Kapitel 5). */
    @Transactional
    public ThemeResponse upload(MultipartFile file, boolean force, User user) {
        requireThemed();
        if (file == null || file.isEmpty()) {
            FieldViolations v = new FieldViolations();
            v.add("file", FieldViolations.NOT_NULL, "error.theme.fileMissing");
            v.throwIfAny();
        }
        if (file.getSize() > themeProperties.getMaxUploadSize().toBytes()) {
            throw PayloadTooLargeException.of("error.theme.tooLarge", themeProperties.getMaxUploadSize().toMegabytes());
        }
        try (InputStream in = file.getInputStream()) {
            Theme theme = install(in, force, false, user.getId());
            log.info("AUDIT theme installed: id={} version={} by={}", theme.getId(), theme.getVersion(), user.getUsername());
            return toResponse(theme, effectiveTheme().map(Theme::getId).orElse(null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Mitgeliefertes Theme beim Start (ADR-023 Kapitel 6): installiert, wenn es fehlt, defekt ist
     * oder eine höhere Version mitgebracht wird.
     *
     * @return installierte Version, leer wenn nichts zu tun war
     */
    @Transactional
    public Optional<Theme> installBundled(InputStream zip) throws IOException {
        Path staging = fileStore.createStaging();
        try {
            Validated validated = extractAndValidate(zip, staging);
            ThemeManifest manifest = validated.manifest();
            Optional<Theme> existing = themeRepository.findById(manifest.id());
            boolean upToDate = existing.isPresent()
                    && fileStore.isIntact(manifest.id())
                    && !version(manifest.version()).isGreaterThan(version(existing.get().getVersion()));
            if (upToDate) {
                return Optional.empty();
            }
            return Optional.of(store(validated.extracted(), manifest, true, null));
        } finally {
            fileStore.discard(staging);
        }
    }

    @Transactional
    public void activate(String id) {
        requireThemed();
        Theme theme = require(id);
        if (!fileStore.isIntact(id)) {
            throw BusinessException.of("error.theme.broken", id);
        }
        siteSettingService.set(ACTIVE_KEY, id);
        log.info("AUDIT theme activated: id={} version={}", id, theme.getVersion());
    }

    @Transactional
    public void delete(String id) {
        requireThemed();
        Theme theme = require(id);
        if (theme.isBundled()) {
            throw ConflictException.of("error.theme.bundledNotDeletable", id);
        }
        if (effectiveTheme().map(Theme::getId).filter(id::equals).isPresent()
                || siteSettingService.get(ACTIVE_KEY).filter(id::equals).isPresent()) {
            throw ConflictException.of("error.theme.activeNotDeletable", id);
        }
        themeRepository.delete(theme);
        fileStore.delete(id);
        log.info("AUDIT theme deleted: id={} version={}", id, theme.getVersion());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private record Validated(ThemePackageReader.Extracted extracted, ThemeManifest manifest) {}

    private Theme install(InputStream zip, boolean force, boolean bundled, UUID userId) throws IOException {
        Path staging = fileStore.createStaging();
        try {
            Validated validated = extractAndValidate(zip, staging);
            ThemeManifest manifest = validated.manifest();
            Optional<Theme> existing = themeRepository.findById(manifest.id());
            if (existing.isPresent() && !force
                    && !version(manifest.version()).isGreaterThan(version(existing.get().getVersion()))) {
                throw ConflictException.of("error.theme.versionNotHigher", manifest.id(), existing.get().getVersion(), manifest.version());
            }
            return store(validated.extracted(), manifest, bundled, userId);
        } finally {
            fileStore.discard(staging);
        }
    }

    private Validated extractAndValidate(InputStream zip, Path staging) throws IOException {
        FieldViolations v = new FieldViolations();
        ThemePackageReader.Extracted extracted = packageReader.extract(zip, staging, v);
        v.throwIfAny();
        JsonNode root = ThemeManifestValidator.parse(extracted.manifest()).orElse(null);
        if (root == null) {
            v.add("manifest", ThemeManifestValidator.MANIFEST_INVALID, "error.theme.manifestInvalidJson");
            v.throwIfAny();
        }
        ThemeManifest manifest = manifestValidator.validate(root, v);
        v.throwIfAny();
        return new Validated(extracted, manifest);
    }

    private Theme store(ThemePackageReader.Extracted extracted, ThemeManifest manifest, boolean bundled, UUID userId)
            throws IOException {
        fileStore.install(manifest.id(), extracted.root());
        Instant now = Instant.now();
        Theme theme = themeRepository.findById(manifest.id())
                .orElseGet(() -> Theme.builder().id(manifest.id()).installedAt(now).build());
        theme.setName(manifest.name());
        theme.setVersion(manifest.version());
        theme.setManifest(new String(extracted.manifest(), StandardCharsets.UTF_8));
        theme.setBundled(theme.isBundled() || bundled);
        theme.setInstalledBy(userId);
        theme.setUpdatedAt(now);
        return themeRepository.save(theme);
    }

    private static SemVer version(String value) {
        return SemVer.parse(value).orElse(new SemVer(0, 0, 0, null));
    }

    private Theme require(String id) {
        return themeRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("error.theme.notFound", id));
    }

    /** Im Modus {@code headless} gibt es keine Theme-Endpunkte (ADR-023 Kapitel 3). */
    private void requireThemed() {
        if (!siteProperties.isThemed()) {
            throw ResourceNotFoundException.of("error.theme.headless");
        }
    }

    private ThemeResponse toResponse(Theme theme, String activeId) {
        ThemeManifest m = manifest(theme);
        return new ThemeResponse(
                theme.getId(), theme.getName(), theme.getVersion(), m.description(), m.author(), m.license(), m.homepage(),
                theme.getId().equals(activeId), theme.isBundled(), fileStore.isIntact(theme.getId()),
                fileStore.file(theme.getId(), "screenshot.png").isPresent(),
                m.menuLocations(), m.sectionTypes(), m.routes() == null ? Map.of() : m.routes(),
                theme.getInstalledAt(), theme.getUpdatedAt());
    }
}
