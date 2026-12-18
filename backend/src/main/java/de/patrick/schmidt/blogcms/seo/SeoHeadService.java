package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.category.CategoryTranslation;
import de.patrick.schmidt.blogcms.category.CategoryTranslationRepository;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.media.ImageReferences;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaRepository;
import de.patrick.schmidt.blogcms.media.MediaVariant;
import de.patrick.schmidt.blogcms.media.dto.PublicMediaResponse;
import de.patrick.schmidt.blogcms.page.Page;
import de.patrick.schmidt.blogcms.page.PageRepository;
import de.patrick.schmidt.blogcms.page.PageStatus;
import de.patrick.schmidt.blogcms.page.section.PageSection;
import de.patrick.schmidt.blogcms.page.section.SectionCodec;
import de.patrick.schmidt.blogcms.post.Post;
import de.patrick.schmidt.blogcms.post.PostRepository;
import de.patrick.schmidt.blogcms.post.PostStatus;
import de.patrick.schmidt.blogcms.redirect.SlugRedirectService;
import de.patrick.schmidt.blogcms.redirect.SlugRedirectType;
import de.patrick.schmidt.blogcms.seo.RouteResolver.RouteMatch;
import de.patrick.schmidt.blogcms.seo.dto.SeoHead;
import de.patrick.schmidt.blogcms.site.SiteSettingService;
import de.patrick.schmidt.blogcms.site.SiteSettingsService;
import de.patrick.schmidt.blogcms.site.dto.PublicSiteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ermittelt den {@link SeoHead} für einen Pfad der Website (ADR-024 Kapitel 4): Status,
 * Titel nach Vorlage, Beschreibung, Canonical, hreflang, Open Graph, Twitter und JSON-LD.
 * Nur veröffentlichte Inhalte; alles andere ist {@code 404}.
 */
@Service
@RequiredArgsConstructor
public class SeoHeadService {

    private static final Pattern PAGE_PARAM = Pattern.compile("(?:^|&)page=(\\d{1,6})(?:&|$)");
    private static final String OG_IMAGE_VARIANT = "large";

    private final RouteResolver routes;
    private final PostRepository postRepository;
    private final PageRepository pageRepository;
    private final CategoryTranslationRepository categoryTranslationRepository;
    private final MediaRepository mediaRepository;
    private final SectionCodec sectionCodec;
    private final SiteSettingService siteSettingService;
    private final SiteSettingsService siteSettingsService;
    private final SeoSettingsService seoSettingsService;
    private final LocaleService localeService;
    private final MessageSource messageSource;
    private final SlugRedirectService slugRedirects;

    /** Daten für JSON-LD, die erst beim Zusammenbauen feststehen. */
    private record LdContext(String url, String imageUrl, String siteName, String logoUrl, String homeUrl, String locale) {}

    /** Inhalt einer Route vor Vorlage, Fallbacks und absoluten URLs. */
    private record Content(
            String locale,
            String path,
            String ogType,
            String title,
            boolean templated,
            String description,
            Map<String, String> alternatePaths,
            Media image,
            boolean noindex,
            Instant publishedTime,
            Instant modifiedTime,
            Function<LdContext, List<Map<String, Object>>> jsonLd
    ) {}

    @Transactional(readOnly = true)
    public SeoHead resolve(String rawPath) {
        String path = rawPath == null || rawPath.isBlank() ? "/" : rawPath.trim();
        int pageNo = pageParam(path);
        Optional<RouteMatch> match = routes.match(path);
        if (match.isEmpty()) {
            return isRoot(path) ? home(defaultLocale(), 1) : notFound(guessLocale(path));
        }
        RouteMatch m = match.get();
        SeoHead head = switch (m.type()) {
            case HOME -> home(m.locale(), pageNo);
            case PAGE -> page(m.locale(), m.slug(), pageNo);
            case BLOG -> blog(m.locale(), pageNo);
            case POST -> post(m.locale(), m.slug());
            case CATEGORY -> category(m.locale(), m.slug(), pageNo);
        };
        return head.status() == 301 ? withQuery(head, path) : head;
    }

    // ── Routen ───────────────────────────────────────────────────────────────

    private SeoHead home(String locale, int pageNo) {
        PublicSiteResponse site = siteSettingsService.getPublic(locale);
        Optional<Page> page = siteSettingService.getHomePageGroupId()
                .flatMap(g -> pageRepository.findByTranslationGroupIdAndLocaleAndStatus(g, locale, PageStatus.PUBLISHED));
        return build(new Content(
                locale,
                routes.path(RouteType.HOME, locale, null),
                "website",
                page.map(Page::getSeoTitle).orElse(site.title()),
                false,
                page.map(Page::getSeoDescription).orElse(site.tagline()),
                allLocales(RouteType.HOME),
                page.map(this::pageImage).orElse(null),
                page.map(Page::isNoindex).orElse(false),
                null,
                page.map(Page::getUpdatedAt).orElse(null),
                ld -> List.of(
                        ld("@context", "https://schema.org", "@type", "WebSite",
                                "name", ld.siteName(), "url", ld.url(), "inLanguage", ld.locale()),
                        ld("@context", "https://schema.org", "@type", "Organization",
                                "name", ld.siteName(), "url", ld.homeUrl(), "logo", ld.logoUrl()))
        ), pageNo);
    }

    private SeoHead page(String locale, String slug, int pageNo) {
        Optional<Page> found = pageRepository.findBySlugAndLocaleAndStatus(slug, locale, PageStatus.PUBLISHED);
        if (found.isEmpty()) {
            return movedOrNotFound(SlugRedirectType.PAGE, RouteType.PAGE, locale, slug);
        }
        Page page = found.get();
        // Die Startseite hat genau eine URL: die der Route „home"
        if (siteSettingService.getHomePageGroupId().filter(page.getTranslationGroupId()::equals).isPresent()) {
            return home(locale, pageNo);
        }
        Map<String, String> alternates = new TreeMap<>();
        pageRepository.findByTranslationGroupIdAndStatus(page.getTranslationGroupId(), PageStatus.PUBLISHED)
                .forEach(p -> alternates.put(p.getLocale(), routes.path(RouteType.PAGE, p.getLocale(), p.getSlug())));
        String title = firstText(page.getSeoTitle(), page.getTitle());
        String description = page.getSeoDescription();
        return build(new Content(
                locale,
                routes.path(RouteType.PAGE, locale, page.getSlug()),
                "website",
                title,
                true,
                description,
                alternates,
                pageImage(page),
                page.isNoindex(),
                null,
                page.getUpdatedAt(),
                ld -> List.of(ld("@context", "https://schema.org", "@type", "WebPage",
                        "name", title, "description", description, "url", ld.url(), "inLanguage", ld.locale()))
        ), pageNo);
    }

    private SeoHead blog(String locale, int pageNo) {
        PublicSiteResponse site = siteSettingsService.getPublic(locale);
        return build(new Content(
                locale,
                routes.path(RouteType.BLOG, locale, null),
                "website",
                message("seo.blog", locale),
                true,
                site.tagline(),
                allLocales(RouteType.BLOG),
                null,
                false,
                null,
                null,
                ld -> List.of()
        ), pageNo);
    }

    private SeoHead post(String locale, String slug) {
        Optional<Post> found = postRepository.findBySlugAndLocaleAndStatus(slug, locale, PostStatus.PUBLISHED);
        if (found.isEmpty()) {
            return movedOrNotFound(SlugRedirectType.POST, RouteType.POST, locale, slug);
        }
        Post post = found.get();
        Map<String, String> alternates = new TreeMap<>();
        postRepository.findByTranslationGroupIdAndStatus(post.getTranslationGroupId(), PostStatus.PUBLISHED)
                .forEach(p -> alternates.put(p.getLocale(), routes.path(RouteType.POST, p.getLocale(), p.getSlug())));
        String description = firstText(post.getSeoDescription(), post.getExcerpt());
        Instant published = post.getPublishedAt() != null ? post.getPublishedAt() : post.getCreatedAt();
        return build(new Content(
                locale,
                routes.path(RouteType.POST, locale, post.getSlug()),
                "article",
                firstText(post.getSeoTitle(), post.getTitle()),
                true,
                description,
                alternates,
                post.getOgImageMedia() != null ? post.getOgImageMedia() : imageOrNull(post.getCoverMedia()),
                post.isNoindex(),
                published,
                post.getUpdatedAt(),
                ld -> List.of(ld("@context", "https://schema.org", "@type", "BlogPosting",
                        "headline", post.getTitle(),
                        "description", description,
                        "datePublished", published == null ? null : published.toString(),
                        "dateModified", post.getUpdatedAt() == null ? null : post.getUpdatedAt().toString(),
                        "author", ld("@type", "Person", "name", post.getAuthor().getUsername()),
                        "image", ld.imageUrl(),
                        "inLanguage", ld.locale(),
                        "mainEntityOfPage", ld.url(),
                        "publisher", ld("@type", "Organization", "name", ld.siteName(), "logo", ld.logoUrl())))
        ), 1);
    }

    private SeoHead category(String locale, String slug, int pageNo) {
        Optional<CategoryTranslation> found = categoryTranslationRepository.findByLocaleAndSlug(locale, slug);
        if (found.isEmpty()) {
            return movedOrNotFound(SlugRedirectType.CATEGORY, RouteType.CATEGORY, locale, slug);
        }
        CategoryTranslation category = found.get();
        Map<String, String> alternates = new TreeMap<>();
        categoryTranslationRepository.findByCategory_Id(category.getCategory().getId()).stream()
                .filter(t -> localeService.isSupported(t.getLocale()))
                .forEach(t -> alternates.put(t.getLocale(), routes.path(RouteType.CATEGORY, t.getLocale(), t.getSlug())));
        return build(new Content(
                locale,
                routes.path(RouteType.CATEGORY, locale, category.getSlug()),
                "website",
                category.getName(),
                true,
                category.getDescription(),
                alternates,
                null,
                false,
                null,
                null,
                ld -> List.of()
        ), pageNo);
    }

    /** Alter Slug → {@code 301} auf die aktuelle URL (ADR-024 Kapitel 8), sonst {@code 404}. */
    private SeoHead movedOrNotFound(SlugRedirectType redirectType, RouteType route, String locale, String slug) {
        return slugRedirects.resolve(redirectType, locale, slug)
                .map(current -> new SeoHead(301, routes.path(route, locale, current),
                        null, null, null, null, locale, null, null, null, null, null, null))
                .orElseGet(() -> notFound(locale));
    }

    /** Query (z. B. {@code ?page=2}) bleibt beim Redirect erhalten; das Fragment sendet der Browser nicht. */
    static SeoHead withQuery(SeoHead head, String requestPath) {
        int q = requestPath.indexOf('?');
        if (q < 0 || head.location() == null) {
            return head;
        }
        int hash = requestPath.indexOf('#', q);
        String query = hash < 0 ? requestPath.substring(q) : requestPath.substring(q, hash);
        return query.length() <= 1 ? head : new SeoHead(head.status(), head.location() + query, head.title(),
                head.description(), head.canonical(), head.robots(), head.locale(), head.path(), head.alternates(),
                head.openGraph(), head.twitter(), head.jsonLd(), head.feeds());
    }

    private SeoHead notFound(String locale) {
        SeoSettingsService.Snapshot seo = seoSettingsService.snapshot();
        PublicSiteResponse site = siteSettingsService.getPublic(locale);
        return new SeoHead(404, null,
                applyTemplate(seo, locale, site.title(), message("seo.notFound", locale)),
                null, null, "noindex", locale, null, null, null, null, null, null);
    }

    // ── Zusammenbau ──────────────────────────────────────────────────────────

    private SeoHead build(Content c, int pageNo) {
        SeoSettingsService.Snapshot seo = seoSettingsService.snapshot();
        PublicSiteResponse site = siteSettingsService.getPublic(c.locale());
        String siteName = site.title();

        String title = c.templated() ? applyTemplate(seo, c.locale(), siteName, c.title()) : firstText(c.title(), siteName);
        String description = blankToNull(c.description());
        String path = pageNo > 1 ? c.path() + "?page=" + pageNo : c.path();
        String canonical = routes.absolute(path).orElse(null);

        String robots;
        if (!seo.indexingEnabled()) {
            robots = "noindex,nofollow";
        } else if (c.noindex() || pageNo > 1) {
            robots = "noindex,follow";
        } else {
            robots = "index,follow";
        }

        List<SeoHead.Alternate> alternates = alternates(c.alternatePaths());
        SeoHead.Image image = ogImage(c.image(), seo, site);
        List<String> localeAlternates = c.alternatePaths().keySet().stream()
                .filter(l -> !l.equals(c.locale()))
                .map(SeoHeadService::ogLocale)
                .toList();

        SeoHead.OpenGraph og = new SeoHead.OpenGraph(
                c.ogType(), firstText(c.title(), siteName), description, canonical, image, siteName,
                ogLocale(c.locale()), localeAlternates.isEmpty() ? null : localeAlternates,
                c.publishedTime(), c.ogType().equals("article") ? c.modifiedTime() : null);

        String logoUrl = Optional.ofNullable(site.logo()).flatMap(l -> routes.absolute(l.url())).orElse(null);
        String homeUrl = routes.url(RouteType.HOME, c.locale(), null).orElse(null);
        List<Map<String, Object>> jsonLd = c.jsonLd().apply(new LdContext(
                canonical, image == null ? null : image.url(), siteName, logoUrl, homeUrl, c.locale()));

        return new SeoHead(200, null, title, description, canonical, robots, c.locale(), path,
                alternates, og, new SeoHead.Twitter(image != null ? "summary_large_image" : "summary"),
                jsonLd.isEmpty() ? null : jsonLd, feeds(c.locale(), siteName));
    }

    /** RSS-Feed der Sprache (ADR-024 Kapitel 7); nur mit absoluter URL. */
    private List<SeoHead.Feed> feeds(String locale, String siteName) {
        return routes.absolute(SeoFilesService.feedPath(locale))
                .map(href -> List.of(new SeoHead.Feed(siteName + " (" + locale + ")", href)))
                .orElse(null);
    }

    /** hreflang nur mit absoluten URLs und mehr als einer Sprachversion; x-default = Default-Locale. */
    private List<SeoHead.Alternate> alternates(Map<String, String> paths) {
        if (paths.size() < 2 || routes.publicUrl().isEmpty()) {
            return null;
        }
        List<SeoHead.Alternate> result = new ArrayList<>();
        paths.forEach((locale, path) -> routes.absolute(path)
                .ifPresent(url -> result.add(new SeoHead.Alternate(locale, url))));
        String def = defaultLocale();
        if (paths.containsKey(def)) {
            routes.absolute(paths.get(def)).ifPresent(url -> result.add(new SeoHead.Alternate("x-default", url)));
        }
        return result;
    }

    /** Bild des Inhalts, sonst Standard-Vorschaubild, sonst Logo; Variante {@code large}. */
    private SeoHead.Image ogImage(Media content, SeoSettingsService.Snapshot seo, PublicSiteResponse site) {
        if (routes.publicUrl().isEmpty()) {
            return null;
        }
        PublicMediaResponse media = PublicMediaResponse.from(imageOrNull(content));
        if (media == null && seo.defaultOgImageId() != null) {
            media = PublicMediaResponse.from(mediaRepository.findById(seo.defaultOgImageId())
                    .filter(ImageReferences::isImage).orElse(null));
        }
        if (media == null) {
            media = site.logo();
        }
        if (media == null) {
            return null;
        }
        MediaVariant large = media.variants() == null ? null : media.variants().get(OG_IMAGE_VARIANT);
        String url = large != null ? large.url() : media.url();
        Integer width = large != null ? Integer.valueOf(large.width()) : media.width();
        Integer height = large != null ? Integer.valueOf(large.height()) : media.height();
        return new SeoHead.Image(routes.absolute(url).orElse(null), width, height, blankToNull(media.alt()));
    }

    /** Vorschaubild der Seite, sonst das Bild der ersten Hero-Sektion. */
    private Media pageImage(Page page) {
        if (page.getOgImageMedia() != null) {
            return page.getOgImageMedia();
        }
        return sectionCodec.read(page.getSections()).stream()
                .filter(s -> "hero".equals(s.type()))
                .findFirst()
                .map(PageSection::data)
                .map(d -> d.get("imageMediaId"))
                .filter(n -> n != null && n.isString())
                .flatMap(n -> parseUuid(n.stringValue()))
                .flatMap(mediaRepository::findById)
                .filter(ImageReferences::isImage)
                .orElse(null);
    }

    private Map<String, String> allLocales(RouteType type) {
        Map<String, String> result = new TreeMap<>();
        localeService.getSupportedLocales().forEach(l ->
                result.put(l.toLanguageTag(), routes.path(type, l.toLanguageTag(), null)));
        return result;
    }

    private String applyTemplate(SeoSettingsService.Snapshot seo, String locale, String siteName, String title) {
        String template = seo.titleTemplate(locale, defaultLocale());
        if (template == null) {
            template = SeoSettingsService.PLACEHOLDER + " · " + siteName;
        }
        return template.replaceFirst(Pattern.quote(SeoSettingsService.PLACEHOLDER), Matcher.quoteReplacement(title));
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String defaultLocale() {
        return localeService.getDefaultLocale().toLanguageTag();
    }

    /** Erstes Pfadsegment als Sprache der 404-Seite, sonst Default-Locale. */
    private String guessLocale(String path) {
        String clean = pathOnly(path);
        String first = Arrays.stream(clean.split("/")).filter(s -> !s.isEmpty()).findFirst().orElse("");
        return localeService.getSupportedLocales().stream()
                .map(Locale::toLanguageTag)
                .filter(t -> t.equalsIgnoreCase(first))
                .findFirst()
                .orElse(defaultLocale());
    }

    private String message(String key, String locale) {
        return messageSource.getMessage(key, null, Locale.forLanguageTag(locale));
    }

    static int pageParam(String path) {
        int q = path.indexOf('?');
        if (q < 0) {
            return 1;
        }
        String query = cutAt(path.substring(q + 1), '#');
        Matcher m = PAGE_PARAM.matcher(query);
        return m.find() ? Math.max(1, Integer.parseInt(m.group(1))) : 1;
    }

    private static boolean isRoot(String path) {
        String clean = pathOnly(path);
        return !clean.isEmpty() && clean.chars().allMatch(c -> c == '/');
    }

    /** Pfad ohne Query und Fragment (indexOf statt Regex: kein Backtracking bei Eingaben wie {@code ####…}). */
    static String pathOnly(String path) {
        return cutAt(cutAt(path, '?'), '#');
    }

    private static String cutAt(String s, char c) {
        int i = s.indexOf(c);
        return i < 0 ? s : s.substring(0, i);
    }

    /** OG-Locale-Format {@code de_DE}; ohne Region nur die Sprache. */
    static String ogLocale(String tag) {
        Locale l = Locale.forLanguageTag(tag);
        return l.getCountry().isEmpty() ? l.getLanguage() : l.getLanguage() + "_" + l.getCountry();
    }

    private static Media imageOrNull(Media media) {
        return ImageReferences.isImage(media) ? media : null;
    }

    private static String firstText(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred : fallback;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static Optional<UUID> parseUuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** JSON-LD-Objekt aus Schlüssel/Wert-Paaren; {@code null}-Werte entfallen. */
    private static Map<String, Object> ld(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                map.put((String) keyValues[i], keyValues[i + 1]);
            }
        }
        return map;
    }
}
