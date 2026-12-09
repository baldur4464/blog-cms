package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.category.CategoryTranslationRepository;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.media.ImageReferences;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaVariant;
import de.patrick.schmidt.blogcms.post.Post;
import de.patrick.schmidt.blogcms.post.PostRepository;
import de.patrick.schmidt.blogcms.seo.SitemapQueries.Row;
import de.patrick.schmidt.blogcms.site.SiteSettingService;
import de.patrick.schmidt.blogcms.site.SiteSettingsService;
import de.patrick.schmidt.blogcms.site.dto.PublicSiteResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaTypeFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Maschinenlesbare Dateien der Website (ADR-024 Kapitel 7): Sitemaps mit hreflang,
 * {@code robots.txt} und RSS 2.0 je Sprache. Sitemaps und Feeds brauchen absolute URLs und
 * gibt es daher nur mit {@code app.site.public-url}.
 */
@Service
@RequiredArgsConstructor
public class SeoFilesService {

    /** Einträge je Post-Sitemap; darüber wird paginiert ({@code sitemap-posts-2.xml} …). */
    static final int POSTS_PER_SITEMAP = 5000;
    /** Posts je Feed. */
    static final int FEED_SIZE = 20;

    private static final String SITEMAP_NS = "http://www.sitemaps.org/schemas/sitemap/0.9";
    private static final String XHTML_NS = "http://www.w3.org/1999/xhtml";
    private static final String ATOM_NS = "http://www.w3.org/2005/Atom";
    private static final String CONTENT_NS = "http://purl.org/rss/1.0/modules/content/";
    private static final String FEED_IMAGE_VARIANT = "large";

    private final RouteResolver routes;
    private final SitemapQueries queries;
    private final PostRepository postRepository;
    private final CategoryTranslationRepository categoryTranslationRepository;
    private final SiteSettingService siteSettingService;
    private final SiteSettingsService siteSettingsService;
    private final SeoSettingsService seoSettingsService;
    private final LocaleService localeService;
    private final FeedMarkdown feedMarkdown;

    /** Eintrag einer Sitemap; {@code alternates}: Sprache → absolute URL. */
    private record Entry(String loc, Instant lastmod, Map<String, String> alternates) {}

    // ── robots.txt ───────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public String robots() {
        SeoSettingsService.Snapshot seo = seoSettingsService.snapshot();
        StringBuilder out = new StringBuilder("User-agent: *\n");
        if (!seo.indexingEnabled()) {
            out.append("Disallow: /\n");
        } else {
            // Die Public API muss erreichbar bleiben: Suchmaschinen rendern das Theme mit ihr
            out.append("Disallow: /admin/\n")
                    .append("Disallow: /api/\n")
                    .append("Allow: /api/public/\n");
            routes.absolute("/sitemap.xml").ifPresent(url -> out.append("\nSitemap: ").append(url).append('\n'));
        }
        if (seo.robotsExtra() != null && !seo.robotsExtra().isBlank()) {
            out.append('\n').append(seo.robotsExtra().strip()).append('\n');
        }
        return out.toString();
    }

    // ── Sitemaps ─────────────────────────────────────────────────────────────

    /** Sitemap-Index; leer, wenn die Indexierung abgeschaltet ist. */
    @Transactional(readOnly = true)
    public Optional<String> sitemapIndex() {
        if (routes.publicUrl().isEmpty()) {
            return Optional.empty();
        }
        List<String> names = new ArrayList<>();
        if (indexingEnabled()) {
            names.add("/sitemap-pages.xml");
            long posts = queries.countPosts();
            int files = (int) Math.max(1, (posts + POSTS_PER_SITEMAP - 1) / POSTS_PER_SITEMAP);
            for (int i = 1; i <= files; i++) {
                names.add(postsSitemapPath(i));
            }
            names.add("/sitemap-categories.xml");
        }
        return Optional.of(xml(w -> {
            w.writeStartElement("sitemapindex");
            w.writeDefaultNamespace(SITEMAP_NS);
            for (String name : names) {
                w.writeStartElement("sitemap");
                element(w, "loc", routes.absolute(name).orElseThrow());
                w.writeEndElement();
            }
            w.writeEndElement();
        }));
    }

    /** Startseite und Blog-Übersicht je Sprache sowie alle indexierbaren Seiten. */
    @Transactional(readOnly = true)
    public Optional<String> sitemapPages() {
        if (routes.publicUrl().isEmpty()) {
            return Optional.empty();
        }
        List<Entry> entries = new ArrayList<>();
        if (indexingEnabled()) {
            List<String> locales = supportedLocales();
            Optional<UUID> homeGroup = siteSettingService.getHomePageGroupId();

            Map<String, Row> homePages = homeGroup.map(queries::homePages).orElse(List.of()).stream()
                    .collect(Collectors.toMap(Row::locale, r -> r, (a, b) -> a));
            Map<String, String> homeUrls = urls(locales, l -> routes.path(RouteType.HOME, l, null));
            for (String locale : locales) {
                Row home = homePages.get(locale);
                if (home == null || !"noindex".equals(home.slug())) {
                    entries.add(new Entry(homeUrls.get(locale), home == null ? null : home.updatedAt(), homeUrls));
                }
            }

            Map<String, Instant> latestPost = queries.latestPostPerLocale().stream()
                    .collect(Collectors.toMap(Row::locale, Row::updatedAt, (a, b) -> a));
            Map<String, String> blogUrls = urls(locales, l -> routes.path(RouteType.BLOG, l, null));
            for (String locale : locales) {
                entries.add(new Entry(blogUrls.get(locale), latestPost.get(locale), blogUrls));
            }

            entries.addAll(grouped(queries.pages(homeGroup), RouteType.PAGE));
        }
        return Optional.of(urlset(entries));
    }

    /** Posts, Seite {@code page} (ab 1); leer, wenn es die Seite nicht gibt. */
    @Transactional(readOnly = true)
    public Optional<String> sitemapPosts(int page) {
        if (routes.publicUrl().isEmpty() || page < 1) {
            return Optional.empty();
        }
        if (!indexingEnabled()) {
            return page == 1 ? Optional.of(urlset(List.of())) : Optional.empty();
        }
        List<Row> rows = queries.posts((page - 1) * POSTS_PER_SITEMAP, POSTS_PER_SITEMAP);
        if (rows.isEmpty() && page > 1) {
            return Optional.empty();
        }
        Set<UUID> groups = rows.stream().map(Row::groupId).collect(Collectors.toSet());
        Map<UUID, List<Row>> siblings = queries.postsInGroups(groups).stream()
                .collect(Collectors.groupingBy(Row::groupId));
        List<Entry> entries = rows.stream()
                .filter(r -> isSupported(r.locale()))
                .map(r -> entry(r, siblings.getOrDefault(r.groupId(), List.of(r)), RouteType.POST))
                .toList();
        return Optional.of(urlset(entries));
    }

    /** Kategorie-Archive mit mindestens einem veröffentlichten Post. */
    @Transactional(readOnly = true)
    public Optional<String> sitemapCategories() {
        if (routes.publicUrl().isEmpty()) {
            return Optional.empty();
        }
        List<Entry> entries = indexingEnabled() ? grouped(queries.categories(), RouteType.CATEGORY) : List.of();
        return Optional.of(urlset(entries));
    }

    static String postsSitemapPath(int page) {
        return page == 1 ? "/sitemap-posts.xml" : "/sitemap-posts-" + page + ".xml";
    }

    // ── Feed ─────────────────────────────────────────────────────────────────

    /** RSS 2.0 mit den neuesten Posts der Sprache; leer bei unbekannter Sprache oder ohne public-url. */
    @Transactional(readOnly = true)
    public Optional<String> feed(String requestedLocale) {
        Optional<String> locale = supportedLocales().stream().filter(l -> l.equalsIgnoreCase(requestedLocale)).findFirst();
        if (locale.isEmpty() || routes.publicUrl().isEmpty()) {
            return Optional.empty();
        }
        String lang = locale.get();
        PublicSiteResponse site = siteSettingsService.getPublic(lang);
        SeoSettingsService.Snapshot seo = seoSettingsService.snapshot();
        List<Post> posts = postRepository.findLatestPublished(lang, PageRequest.of(0, FEED_SIZE));
        String self = routes.absolute(feedPath(lang)).orElseThrow();

        return Optional.of(xml(w -> {
            w.writeStartElement("rss");
            w.writeAttribute("version", "2.0");
            w.writeNamespace("atom", ATOM_NS);
            w.writeNamespace("content", CONTENT_NS);
            w.writeStartElement("channel");
            element(w, "title", site.title());
            element(w, "link", routes.url(RouteType.HOME, lang, null).orElseThrow());
            element(w, "description", site.tagline() != null ? site.tagline() : site.title());
            element(w, "language", lang);
            element(w, "generator", "blog-cms");
            posts.stream().map(this::changed).max(Comparator.naturalOrder())
                    .ifPresent(last -> element(w, "lastBuildDate", rfc822(last)));
            w.writeEmptyElement("atom", "link", ATOM_NS);
            w.writeAttribute("href", self);
            w.writeAttribute("rel", "self");
            w.writeAttribute("type", "application/rss+xml");

            for (Post post : posts) {
                w.writeStartElement("item");
                element(w, "title", post.getTitle());
                element(w, "link", routes.url(RouteType.POST, lang, post.getSlug()).orElseThrow());
                w.writeStartElement("guid");
                w.writeAttribute("isPermaLink", "false");
                w.writeCharacters("urn:uuid:" + post.getId());
                w.writeEndElement();
                element(w, "pubDate", rfc822(published(post)));
                if (post.getExcerpt() != null && !post.getExcerpt().isBlank()) {
                    element(w, "description", post.getExcerpt().strip());
                }
                if (post.getCategory() != null) {
                    categoryTranslationRepository.findByCategory_IdAndLocale(post.getCategory().getId(), lang)
                            .ifPresent(c -> element(w, "category", c.getName()));
                }
                enclosure(w, post.getCoverMedia());
                if (seo.feedFullContent()) {
                    w.writeStartElement("content", "encoded", CONTENT_NS);
                    w.writeCData(cdataSafe(feedMarkdown.toHtml(post.getContent(),
                            path -> routes.absolute(path).orElse(path))));
                    w.writeEndElement();
                }
                w.writeEndElement();
            }
            w.writeEndElement();
            w.writeEndElement();
        }));
    }

    public static String feedPath(String locale) {
        return "/" + locale + "/feed.xml";
    }

    public String defaultLocale() {
        return localeService.getDefaultLocale().toLanguageTag();
    }

    private void enclosure(XMLStreamWriter w, Media media) throws XMLStreamException {
        if (!ImageReferences.isImage(media)) {
            return;
        }
        MediaVariant large = media.getVariants() == null ? null : media.getVariants().get(FEED_IMAGE_VARIANT);
        String url = large != null ? large.url() : media.getUrl();
        long size = large != null ? large.size() : media.getSize() == null ? 0 : media.getSize();
        String type = MediaTypeFactory.getMediaType(url).map(Object::toString).orElse(media.getMimeType());
        w.writeEmptyElement("enclosure");
        w.writeAttribute("url", routes.absolute(url).orElseThrow());
        w.writeAttribute("length", Long.toString(size));
        w.writeAttribute("type", type);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Einträge mit hreflang über alle Sprachversionen derselben Gruppe. */
    private List<Entry> grouped(List<Row> rows, RouteType type) {
        List<Row> supported = rows.stream().filter(r -> isSupported(r.locale())).toList();
        Map<UUID, List<Row>> byGroup = supported.stream().collect(Collectors.groupingBy(Row::groupId));
        return supported.stream().map(r -> entry(r, byGroup.get(r.groupId()), type)).toList();
    }

    private Entry entry(Row row, List<Row> siblings, RouteType type) {
        Map<String, String> alternates = new TreeMap<>();
        siblings.stream().filter(s -> isSupported(s.locale()))
                .forEach(s -> alternates.put(s.locale(), absolute(routes.path(type, s.locale(), s.slug()))));
        return new Entry(absolute(routes.path(type, row.locale(), row.slug())), row.updatedAt(), alternates);
    }

    private Map<String, String> urls(List<String> locales, java.util.function.Function<String, String> path) {
        Map<String, String> result = new TreeMap<>();
        locales.forEach(l -> result.put(l, absolute(path.apply(l))));
        return result;
    }

    private String urlset(List<Entry> entries) {
        String def = defaultLocale();
        return xml(w -> {
            w.writeStartElement("urlset");
            w.writeDefaultNamespace(SITEMAP_NS);
            w.writeNamespace("xhtml", XHTML_NS);
            for (Entry e : entries) {
                w.writeStartElement("url");
                element(w, "loc", e.loc());
                if (e.lastmod() != null) {
                    element(w, "lastmod", e.lastmod().truncatedTo(ChronoUnit.SECONDS).toString());
                }
                // hreflang nur bei mehreren Sprachversionen; x-default = Default-Locale
                if (e.alternates().size() > 1) {
                    for (Map.Entry<String, String> alt : e.alternates().entrySet()) {
                        alternateLink(w, alt.getKey(), alt.getValue());
                    }
                    if (e.alternates().containsKey(def)) {
                        alternateLink(w, "x-default", e.alternates().get(def));
                    }
                }
                w.writeEndElement();
            }
            w.writeEndElement();
        });
    }

    private static void alternateLink(XMLStreamWriter w, String hreflang, String href) throws XMLStreamException {
        w.writeEmptyElement("xhtml", "link", XHTML_NS);
        w.writeAttribute("rel", "alternate");
        w.writeAttribute("hreflang", hreflang);
        w.writeAttribute("href", href);
    }

    private boolean indexingEnabled() {
        return seoSettingsService.snapshot().indexingEnabled();
    }

    private List<String> supportedLocales() {
        return localeService.getSupportedLocales().stream().map(Locale::toLanguageTag).toList();
    }

    private boolean isSupported(String locale) {
        return supportedLocales().contains(locale);
    }

    private String absolute(String path) {
        return routes.absolute(path).orElseThrow();
    }

    private Instant published(Post post) {
        return post.getPublishedAt() != null ? post.getPublishedAt() : post.getCreatedAt();
    }

    private Instant changed(Post post) {
        return post.getUpdatedAt() != null ? post.getUpdatedAt() : published(post);
    }

    static String rfc822(Instant instant) {
        return DateTimeFormatter.RFC_1123_DATE_TIME.format(instant.atOffset(ZoneOffset.UTC));
    }

    /** {@code ]]>} beendet sonst den CDATA-Abschnitt. */
    static String cdataSafe(String value) {
        return value.replace("]]>", "]]]]><![CDATA[>");
    }

    @FunctionalInterface
    private interface XmlBody {
        void write(XMLStreamWriter writer) throws XMLStreamException;
    }

    private static String xml(XmlBody body) {
        try {
            StringWriter out = new StringWriter();
            XMLStreamWriter w = XMLOutputFactory.newInstance().createXMLStreamWriter(out);
            w.writeStartDocument("UTF-8", "1.0");
            body.write(w);
            w.writeEndDocument();
            w.close();
            return out.toString();
        } catch (XMLStreamException e) {
            throw new IllegalStateException("XML generation failed", e);
        }
    }

    private static void element(XMLStreamWriter w, String name, String text) {
        try {
            w.writeStartElement(name);
            w.writeCharacters(text == null ? "" : text);
            w.writeEndElement();
        } catch (XMLStreamException e) {
            throw new IllegalStateException(e);
        }
    }
}
