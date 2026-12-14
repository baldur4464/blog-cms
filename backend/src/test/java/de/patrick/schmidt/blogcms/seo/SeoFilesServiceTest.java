package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.config.I18nProperties;
import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SeoFilesServiceTest {

    private static SeoFilesService service(String publicUrl, boolean indexing, String extra) {
        SiteProperties props = new SiteProperties();
        props.setPublicUrl(publicUrl);
        props.setRoutes(Map.of());
        LocaleService locales = new LocaleService(new I18nProperties());
        RouteResolver routes = new RouteResolver(props, locales,
                new StaticListableBeanFactory().getBeanProvider(RouteSource.class));
        SeoSettingsService seo = mock(SeoSettingsService.class);
        when(seo.snapshot()).thenReturn(new SeoSettingsService.Snapshot(Map.of(), null, indexing, false, extra));
        return new SeoFilesService(routes, null, null, null, null, null, seo, locales, new FeedMarkdown());
    }

    @Test
    void robotsKeepsPublicApiCrawlableAndPointsToSitemap() {
        String robots = service("https://example.com", true, null).robots();
        assertThat(robots).isEqualTo("""
                User-agent: *
                Disallow: /admin/
                Disallow: /api/
                Allow: /api/public/

                Sitemap: https://example.com/sitemap.xml
                """);
    }

    @Test
    void robotsWithoutPublicUrlHasNoSitemapButExtraRules() {
        String robots = service(null, true, "  User-agent: GPTBot\nDisallow: /  ").robots();
        assertThat(robots).doesNotContain("Sitemap:").endsWith("\nUser-agent: GPTBot\nDisallow: /\n");
    }

    @Test
    void robotsBlocksEverythingWhenIndexingIsDisabled() {
        String robots = service("https://example.com", false, null).robots();
        assertThat(robots).isEqualTo("User-agent: *\nDisallow: /\n");
    }

    @Test
    void sitemapsNeedPublicUrl() {
        assertThat(service(null, true, null).sitemapIndex()).isEmpty();
        assertThat(service(null, true, null).feed("de")).isEmpty();
    }

    @Test
    void sitemapIndexIsEmptyWhenIndexingIsDisabled() {
        assertThat(service("https://example.com", false, null).sitemapIndex()).get().asString()
                .contains("<sitemapindex xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\"></sitemapindex>");
    }

    @Test
    void helpers() {
        assertThat(SeoFilesService.postsSitemapPath(1)).isEqualTo("/sitemap-posts.xml");
        assertThat(SeoFilesService.postsSitemapPath(3)).isEqualTo("/sitemap-posts-3.xml");
        assertThat(SeoFilesService.rfc822(Instant.parse("2026-03-01T08:05:00Z"))).isEqualTo("Sun, 1 Mar 2026 08:05:00 GMT");
        assertThat(SeoFilesService.cdataSafe("a]]>b")).isEqualTo("a]]]]><![CDATA[>b");
    }

    @Test
    void feedMarkdownEscapesHtmlAndMakesLinksAbsolute() {
        String html = new FeedMarkdown().toHtml("""
                Text <script>alert(1)</script> [link](/de/blog/x) [ext](https://a.b) [bad](javascript:alert(1))

                ![img](/media/a.jpg)

                | a | b |
                |---|---|
                | ~~x~~ | y |
                """, p -> "https://example.com" + p);
        assertThat(html)
                .contains("&lt;script&gt;")
                .doesNotContain("<script>")
                .contains("href=\"https://example.com/de/blog/x\"")
                .contains("href=\"https://a.b\"")
                .doesNotContain("javascript:")
                .contains("src=\"https://example.com/media/a.jpg\"")
                .contains("<table>")
                .contains("<del>x</del>");
    }
}
