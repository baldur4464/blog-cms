package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.seo.dto.SeoHead;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SeoHeadRendererTest {

    private final SeoHeadRenderer renderer = new SeoHeadRenderer(JsonMapper.builder().build());

    private static SeoHead head(String title, String description, List<Map<String, Object>> jsonLd) {
        return new SeoHead(200, null, title, description, "https://example.com/de/x", "index,follow", "de", "/de/x",
                List.of(new SeoHead.Alternate("de", "https://example.com/de/x"), new SeoHead.Alternate("en", "https://example.com/en/x")),
                new SeoHead.OpenGraph("article", title, description, "https://example.com/de/x",
                        new SeoHead.Image("https://example.com/media/a-large.jpg", 1600, 900, "Bild \"A\""),
                        "Site", "de", List.of("en"), null, null),
                new SeoHead.Twitter("summary_large_image"), jsonLd, null);
    }

    @Test
    void injectsAtMarkerAndSetsLang() {
        String html = "<!doctype html><html><head><meta charset=\"UTF-8\" />\n<!--blog-cms:head-->\n</head><body></body></html>";
        String out = renderer.inject(html, head("Titel", "Beschreibung", null));

        assertThat(out).startsWith("<!doctype html><html lang=\"de\"><head>");
        assertThat(out).doesNotContain("<!--blog-cms:head-->");
        assertThat(out).contains("<title data-seo>Titel</title>");
        assertThat(out).contains("<meta name=\"description\" content=\"Beschreibung\" data-seo>");
        assertThat(out).contains("<link rel=\"canonical\" href=\"https://example.com/de/x\" data-seo>");
        assertThat(out).contains("<link rel=\"alternate\" hreflang=\"en\" href=\"https://example.com/en/x\" data-seo>");
        assertThat(out).contains("<meta property=\"og:image:width\" content=\"1600\" data-seo>");
        assertThat(out).contains("<meta property=\"og:locale:alternate\" content=\"en\" data-seo>");
        assertThat(out).contains("<script id=\"blog-cms-seo\" type=\"application/json\">{\"status\":200");
    }

    @Test
    void withoutMarkerInsertsBeforeHeadEndAndReplacesLang() {
        String html = "<html lang=\"en\" class=\"x\"><head><title>alt</title></HEAD><body></body></html>";
        String out = renderer.inject(html, head("T", null, null));
        assertThat(out).startsWith("<html lang=\"de\" class=\"x\"><head><title>alt</title><title data-seo>T</title>");
        assertThat(out).contains("</HEAD>");
        assertThat(out).doesNotContain("name=\"description\"");
    }

    @Test
    void escapesValuesAndJson() {
        String evil = "</script><script>alert(1)</script> & \"x\"";
        String out = renderer.render(head(evil, evil, List.of(Map.of("@type", "WebPage", "name", evil))));

        assertThat(out).contains("<title data-seo>&lt;/script&gt;&lt;script&gt;alert(1)&lt;/script&gt; &amp; \"x\"</title>");
        assertThat(out).contains("content=\"&lt;/script&gt;&lt;script&gt;alert(1)&lt;/script&gt; &amp; &quot;x&quot;\"");
        assertThat(out).contains("content=\"Bild &quot;A&quot;\"");
        // Nur die eigenen, erzeugten Script-Tags – nichts aus den Werten
        assertThat(out.split("</script>", -1)).hasSize(3);
        assertThat(out).contains("\\u003c/script\\u003e");
    }

    @Test
    void leavesHtmlWithoutHeadUnchanged() {
        assertThat(renderer.inject("<p>kein head</p>", head("T", null, null))).isEqualTo("<p>kein head</p>");
    }
}
