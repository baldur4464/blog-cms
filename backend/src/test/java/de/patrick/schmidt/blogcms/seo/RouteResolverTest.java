package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.config.I18nProperties;
import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.seo.RouteResolver.RouteMatch;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RouteResolverTest {

    private static RouteResolver resolver(String publicUrl, Map<String, String> configured, RouteSource... sources) {
        SiteProperties props = new SiteProperties();
        props.setPublicUrl(publicUrl);
        props.setRoutes(configured);
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        for (int i = 0; i < sources.length; i++) {
            beans.addBean("source" + i, sources[i]);
        }
        return new RouteResolver(props, new LocaleService(new I18nProperties()), beans.getBeanProvider(RouteSource.class));
    }

    private static RouteResolver defaults() {
        return resolver("https://example.com/", Map.of());
    }

    // ── Pfad → Inhalt ─────────────────────────────────────────────────────

    @Test
    void matchesDefaultSchema() {
        RouteResolver r = defaults();
        assertThat(r.match("/de/")).contains(new RouteMatch(RouteType.HOME, "de", null));
        assertThat(r.match("/de")).contains(new RouteMatch(RouteType.HOME, "de", null));
        assertThat(r.match("/en/about")).contains(new RouteMatch(RouteType.PAGE, "en", "about"));
        assertThat(r.match("/de/blog")).contains(new RouteMatch(RouteType.BLOG, "de", null));
        assertThat(r.match("/de/blog/")).contains(new RouteMatch(RouteType.BLOG, "de", null));
        assertThat(r.match("/de/blog/mein-post")).contains(new RouteMatch(RouteType.POST, "de", "mein-post"));
        assertThat(r.match("/de/category/news/")).contains(new RouteMatch(RouteType.CATEGORY, "de", "news"));
        assertThat(r.match("/de/category/3d-print")).contains(new RouteMatch(RouteType.CATEGORY, "de", "3d-print"));
    }

    @Test
    void ignoresQueryAndFragmentAndDecodesSlug() {
        RouteResolver r = defaults();
        assertThat(r.match("/de/blog/caf%C3%A9?utm=x#top")).contains(new RouteMatch(RouteType.POST, "de", "café"));
    }

    @Test
    void normalizesLocaleCase() {
        assertThat(defaults().match("/DE/blog")).contains(new RouteMatch(RouteType.BLOG, "de", null));
    }

    @Test
    void rejectsUnknownLocalesAndUnknownPaths() {
        RouteResolver r = defaults();
        assertThat(r.match("/fr/blog")).isEmpty();
        assertThat(r.match("/de-AT/blog")).isEmpty();
        assertThat(r.match("/")).isEmpty();
        assertThat(r.match("/de/blog/a/b")).isEmpty();
        assertThat(r.match("/de/a%2Fb")).isEmpty();
        assertThat(r.match("/assets/index.js")).isEmpty();
    }

    // ── Inhalt → URL ──────────────────────────────────────────────────────

    @Test
    void buildsPathsAndAbsoluteUrls() {
        RouteResolver r = defaults();
        assertThat(r.publicUrl()).contains("https://example.com");
        assertThat(r.path(RouteType.HOME, "de", null)).isEqualTo("/de/");
        assertThat(r.url(RouteType.POST, "en", "hello world")).contains("https://example.com/en/blog/hello%20world");
        assertThat(r.url(RouteType.CATEGORY, "de", "news")).contains("https://example.com/de/category/news");
    }

    @Test
    void noAbsoluteUrlsWithoutValidPublicUrl() {
        assertThat(resolver(null, Map.of()).url(RouteType.BLOG, "de", null)).isEmpty();
        assertThat(resolver("  ", Map.of()).publicUrl()).isEmpty();
        assertThat(resolver("example.com", Map.of()).publicUrl()).isEmpty();
        assertThat(resolver("ftp://example.com", Map.of()).publicUrl()).isEmpty();
        assertThat(resolver("https://example.com/site/", Map.of()).url(RouteType.BLOG, "de", null))
                .contains("https://example.com/site/de/blog");
    }

    // ── Quellen ───────────────────────────────────────────────────────────

    @Test
    void themeRoutesWinOverConfiguration() {
        RouteSource theme = () -> Optional.of(Map.of("post", "/{locale}/posts/{slug}.html"));
        RouteResolver r = resolver("https://example.com", Map.of("post", "/{locale}/p/{slug}"), theme);
        assertThat(r.path(RouteType.POST, "de", "x")).isEqualTo("/de/posts/x.html");
        assertThat(r.match("/de/posts/x.html")).contains(new RouteMatch(RouteType.POST, "de", "x"));
        // Nicht deklarierte Routen behalten den Default
        assertThat(r.path(RouteType.BLOG, "de", null)).isEqualTo("/de/blog");
    }

    @Test
    void configurationAppliesWhenNoSourceDeclaresRoutes() {
        RouteSource none = Optional::empty;
        RouteResolver r = resolver("https://example.com", Map.of("post", "/{locale}/p/{slug}"), none);
        assertThat(r.match("/en/p/x")).contains(new RouteMatch(RouteType.POST, "en", "x"));
    }

    @Test
    void routesWithoutLocaleUseDefaultLocale() {
        RouteResolver r = resolver("https://example.com", Map.of("home", "/", "post", "/blog/{slug}", "page", "/{slug}"));
        assertThat(r.match("/")).contains(new RouteMatch(RouteType.HOME, "de", null));
        assertThat(r.match("/blog/x")).contains(new RouteMatch(RouteType.POST, "de", "x"));
        assertThat(r.match("/impressum")).contains(new RouteMatch(RouteType.PAGE, "de", "impressum"));
    }

    @Test
    void invalidDeclarationsFallBackToDefault() {
        List<String> problems = new ArrayList<>();
        RouteTemplates t = RouteTemplates.of(Map.of(
                "post", "/{locale}/blog",            // ohne {slug}
                "home", "/{locale}/{slug}",          // Slug, wo keiner sein darf
                "page", "/{locale}/{id}",            // unbekannter Platzhalter
                "category", "kategorie/{slug}",      // ohne führendes /
                "tag", "/{locale}/tag/{slug}"), problems::add);
        assertThat(t.pattern(RouteType.POST)).isEqualTo("/{locale}/blog/{slug}");
        assertThat(t.pattern(RouteType.HOME)).isEqualTo("/{locale}/");
        assertThat(t.pattern(RouteType.PAGE)).isEqualTo("/{locale}/{slug}");
        assertThat(t.pattern(RouteType.CATEGORY)).isEqualTo("/{locale}/category/{slug}");
        assertThat(problems).hasSize(5);
    }

    @Test
    void moreSpecificPatternWins() {
        // /de/blog ist die Blog-Übersicht, nicht die Seite „blog“; /de/category/x keine Seite
        RouteTemplates t = RouteTemplates.defaults();
        assertThat(t.matches("/de/blog").getFirst().type()).isEqualTo(RouteType.BLOG);
        assertThat(t.matches("/de/category/x").getFirst().type()).isEqualTo(RouteType.CATEGORY);
    }
}
