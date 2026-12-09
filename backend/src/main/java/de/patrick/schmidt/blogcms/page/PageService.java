package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.media.ImageReferences;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.PageResponse;
import de.patrick.schmidt.blogcms.common.SlugUtils;
import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import de.patrick.schmidt.blogcms.common.exception.ConflictException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.config.PageProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.link.ContentReferenceChecker;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import de.patrick.schmidt.blogcms.link.LinkResolver;
import de.patrick.schmidt.blogcms.page.dto.*;
import de.patrick.schmidt.blogcms.page.section.*;
import de.patrick.schmidt.blogcms.redirect.SlugMovedException;
import de.patrick.schmidt.blogcms.redirect.SlugRedirectService;
import de.patrick.schmidt.blogcms.redirect.SlugRedirectType;
import de.patrick.schmidt.blogcms.redirect.dto.SlugRedirectResponse;
import de.patrick.schmidt.blogcms.site.SiteSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Seiten, Sektionen und Startseite (ADR-020). */
@Service
@RequiredArgsConstructor
public class PageService {

    /** Länge von {@code pages.slug} (V17). */
    private static final int SLUG_MAX_LENGTH = 280;

    private final PageRepository pageRepository;
    private final SectionCodec sectionCodec;
    private final SectionValidator sectionValidator;
    private final SectionResolver sectionResolver;
    private final ContentReferenceChecker referenceChecker;
    private final LinkResolver linkResolver;
    private final SiteSettingService siteSettingService;
    private final LocaleService localeService;
    private final PageProperties pageProperties;
    private final ImageReferences imageReferences;
    private final SlugRedirectService slugRedirects;

    // ── Public API ──────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PageDetailResponse findPublishedBySlug(String slug, String locale) {
        Page page = pageRepository.findBySlugAndLocaleAndStatus(slug, locale, PageStatus.PUBLISHED)
                .orElseThrow(() -> slugRedirects.resolve(SlugRedirectType.PAGE, locale, slug)
                        .<RuntimeException>map(SlugMovedException::new)
                        .orElseGet(() -> ResourceNotFoundException.of("error.page.notFound", slug)));
        return toPublicDetail(page);
    }

    /** Startseite in der Locale; kein Body-Fallback auf andere Sprachen (ADR-020 Kapitel 5). */
    @Transactional(readOnly = true)
    public PageDetailResponse findPublishedHome(String locale) {
        UUID groupId = siteSettingService.getHomePageGroupId()
                .orElseThrow(() -> ResourceNotFoundException.of("error.page.homeNotSet"));
        Page page = pageRepository.findByTranslationGroupIdAndLocaleAndStatus(groupId, locale, PageStatus.PUBLISHED)
                .orElseThrow(() -> ResourceNotFoundException.of("error.page.homeNotAvailable", locale));
        return toPublicDetail(page);
    }

    // ── Admin API ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PageResponse<PageSummaryResponse> findAll(String locale, PageStatus status, String q, Pageable pageable) {
        Optional<UUID> home = siteSettingService.getHomePageGroupId();
        return PageResponse.from(pageRepository.search(status, locale, blankToNull(q), pageable),
                p -> PageSummaryResponse.from(p, isHome(p, home)));
    }

    @Transactional(readOnly = true)
    public PageDetailResponse findById(UUID id) {
        return toAdminDetail(getOrThrow(id));
    }

    @Transactional
    public PageDetailResponse create(CreatePageRequest request) {
        String locale = requireSupportedLocale(request.locale());
        UUID groupId = resolveTranslationGroup(request.translationOf(), locale);

        FieldViolations violations = new FieldViolations();
        List<PageSection> sections = validateSections(request.sections(), violations);
        Media ogImage = imageReferences.resolve(request.ogImageMediaId(), "ogImageMediaId", violations);

        // ID vorab vergeben, damit der Fallback-Slug die echte ID enthält (ADR-011 Kapitel 5)
        UUID id = UUID.randomUUID();
        String slug = hasText(request.slug())
                ? explicitSlug(request.slug(), locale, null, violations)
                : resolveUniqueSlug(SlugUtils.toSlugOrFallback(request.title(), "page", id, SLUG_MAX_LENGTH), locale, null);
        violations.throwIfAny();
        slugRedirects.slugTaken(SlugRedirectType.PAGE, locale, slug);

        Page page = Page.builder()
                .locale(locale)
                .translationGroupId(groupId)
                .title(request.title())
                .slug(slug)
                .seoTitle(blankToNull(request.seoTitle()))
                .seoDescription(blankToNull(request.seoDescription()))
                .ogImageMedia(ogImage)
                .noindex(Boolean.TRUE.equals(request.noindex()))
                .sections(sectionCodec.write(sections))
                .status(PageStatus.DRAFT)
                .build();
        page.setId(id);
        return toAdminDetail(pageRepository.save(page));
    }

    @Transactional
    public PageDetailResponse update(UUID id, UpdatePageRequest request) {
        Page page = getOrThrow(id);

        FieldViolations violations = new FieldViolations();
        List<PageSection> sections = validateSections(request.sections(), violations);
        Media ogImage = imageReferences.resolve(request.ogImageMediaId(), "ogImageMediaId", violations);
        // Slug bleibt bei Titeländerung stabil; nur explizit überschreibbar (ADR-011 Kapitel 6)
        String slug = page.getSlug();
        if (hasText(request.slug())) {
            slug = explicitSlug(request.slug(), page.getLocale(), page.getId(), violations);
        }
        violations.throwIfAny();

        page.setTitle(request.title());
        if (!slug.equals(page.getSlug())) {
            // Alte URL veröffentlichter Seiten bleibt per 301 erreichbar (ADR-024 Kapitel 8)
            if (page.getStatus() == PageStatus.PUBLISHED) {
                slugRedirects.slugChanged(SlugRedirectType.PAGE, page.getLocale(), page.getId(), page.getSlug(), slug);
            } else {
                slugRedirects.slugTaken(SlugRedirectType.PAGE, page.getLocale(), slug);
            }
        }
        page.setSlug(slug);
        page.setSeoTitle(blankToNull(request.seoTitle()));
        page.setSeoDescription(blankToNull(request.seoDescription()));
        page.setOgImageMedia(ogImage);
        page.setNoindex(Boolean.TRUE.equals(request.noindex()));
        page.setSections(sectionCodec.write(sections));
        page.setSectionsSchemaVersion(Page.SECTIONS_SCHEMA_VERSION);
        return toAdminDetail(pageRepository.save(page));
    }

    @Transactional
    public PageDetailResponse changeStatus(UUID id, PageStatus newStatus) {
        Page page = getOrThrow(id);
        PageStatusTransition.validate(page.getStatus(), newStatus);
        page.setStatus(newStatus);
        if (newStatus == PageStatus.PUBLISHED && page.getPublishedAt() == null) {
            page.setPublishedAt(Instant.now());
        }
        return toAdminDetail(pageRepository.save(page));
    }

    /** Wie bei Posts (ADR-004 Patch 2): DRAFT/ARCHIVED werden gelöscht, PUBLISHED archiviert. */
    @Transactional
    public void delete(UUID id) {
        Page page = getOrThrow(id);
        if (page.getStatus() == PageStatus.PUBLISHED) {
            changeStatus(id, PageStatus.ARCHIVED);
        } else {
            slugRedirects.deleteAll(SlugRedirectType.PAGE, page.getId());
            pageRepository.delete(page);
        }
    }

    // ── Slug-Redirects (ADR-024 Kapitel 8) ──────────────────────────────────

    @Transactional(readOnly = true)
    public List<SlugRedirectResponse> findRedirects(UUID id) {
        getOrThrow(id);
        return slugRedirects.list(SlugRedirectType.PAGE, id);
    }

    @Transactional
    public void deleteRedirect(UUID id, UUID redirectId) {
        getOrThrow(id);
        slugRedirects.delete(SlugRedirectType.PAGE, id, redirectId);
    }

    @Transactional(readOnly = true)
    public List<SectionTypeResponse> sectionTypes() {
        return Arrays.stream(SectionType.values()).map(SectionTypeResponse::from).toList();
    }

    // ── Startseite ──────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public HomePageResponse getHome() {
        Optional<UUID> groupId = siteSettingService.getHomePageGroupId();
        if (groupId.isEmpty()) {
            return new HomePageResponse(null, List.of());
        }
        List<PageSummaryResponse> pages = pageRepository.findByTranslationGroupId(groupId.get()).stream()
                .map(p -> PageSummaryResponse.from(p, true))
                .toList();
        return new HomePageResponse(groupId.get(), pages);
    }

    @Transactional
    public HomePageResponse setHome(UUID pageId) {
        Page page = getOrThrow(pageId);
        siteSettingService.set(SiteSettingService.HOME_PAGE_GROUP_ID, page.getTranslationGroupId().toString());
        return getHome();
    }

    @Transactional
    public void clearHome() {
        siteSettingService.remove(SiteSettingService.HOME_PAGE_GROUP_ID);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private List<PageSection> validateSections(List<PageSection> sections, FieldViolations violations) {
        ContentReferences refs = new ContentReferences();
        List<PageSection> validated = sectionValidator.validate(sections, violations, refs);
        referenceChecker.check(refs, violations);
        return validated;
    }

    private PageDetailResponse toAdminDetail(Page page) {
        return PageDetailResponse.from(page, sectionCodec.read(page.getSections()),
                pageRepository.findByTranslationGroupId(page.getTranslationGroupId()),
                isHome(page, siteSettingService.getHomePageGroupId()));
    }

    private PageDetailResponse toPublicDetail(Page page) {
        LinkResolver.Context links = linkResolver.forLocale(page.getLocale());
        List<PageSection> sections = sectionResolver.resolve(sectionCodec.read(page.getSections()), page.getLocale(), links);
        return PageDetailResponse.from(page, sections,
                pageRepository.findByTranslationGroupIdAndStatus(page.getTranslationGroupId(), PageStatus.PUBLISHED),
                isHome(page, siteSettingService.getHomePageGroupId()));
    }

    private static boolean isHome(Page page, Optional<UUID> homeGroupId) {
        return homeGroupId.map(page.getTranslationGroupId()::equals).orElse(false);
    }

    private String requireSupportedLocale(String tag) {
        return localeService.match(tag)
                .map(Locale::toLanguageTag)
                .orElseThrow(() -> BusinessException.of("error.locale.unsupported", tag));
    }

    /** Wie bei Posts (ADR-018 Kapitel 10): Anhängen an eine Gruppe, höchstens eine Version je Sprache. */
    private UUID resolveTranslationGroup(UUID translationOf, String locale) {
        if (translationOf == null) {
            return UUID.randomUUID();
        }
        UUID groupId = pageRepository.findById(translationOf)
                .map(Page::getTranslationGroupId)
                .orElse(translationOf);
        List<Page> siblings = pageRepository.findByTranslationGroupId(groupId);
        if (siblings.isEmpty()) {
            throw ResourceNotFoundException.of("error.page.notFound", translationOf);
        }
        if (siblings.stream().anyMatch(p -> p.getLocale().equals(locale))) {
            throw ConflictException.of("error.page.translationExists", locale);
        }
        return groupId;
    }

    /** Explizit gesetzter Slug: normalisiert, nicht reserviert, Kollision → Suffix (ADR-011 / ADR-020 Kapitel 10). */
    private String explicitSlug(String input, String locale, UUID selfId, FieldViolations violations) {
        String explicit = SlugUtils.normalizeExplicit(input, SLUG_MAX_LENGTH);
        if (explicit.isEmpty()) {
            violations.add("slug", FieldViolations.PATTERN, "error.slug.invalid", input);
            return null;
        }
        if (pageProperties.isReserved(explicit)) {
            violations.add("slug", FieldViolations.RESERVED, "error.page.slugReserved", explicit);
            return null;
        }
        return resolveUniqueSlug(explicit, locale, selfId);
    }

    /** Kollisionsauflösung innerhalb einer Locale; reservierte Slugs gelten als belegt. */
    private String resolveUniqueSlug(String base, String locale, UUID selfId) {
        String slug = base;
        int counter = 2;
        while (pageProperties.isReserved(slug) || (selfId == null
                ? pageRepository.existsBySlugAndLocale(slug, locale)
                : pageRepository.existsBySlugAndLocaleAndIdNot(slug, locale, selfId))) {
            slug = base + "-" + counter++;
        }
        return slug;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String blankToNull(String s) {
        return hasText(s) ? s.trim() : null;
    }

    public Page getOrThrow(UUID id) {
        return pageRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("error.page.notFound", id));
    }
}
