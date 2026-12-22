package de.patrick.schmidt.blogcms.content;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlContentSanitizerTest {

    private final HtmlContentSanitizer sanitizer = new HtmlContentSanitizer();

    private String clean(String html) {
        return sanitizer.sanitize(html).html();
    }

    /** Gemeinsam mit dem Editor-Test im Admin (ADR-027 Kapitel 8). */
    static List<String> vocabulary() throws Exception {
        try (InputStream in = HtmlContentSanitizerTest.class.getResourceAsStream("/content/vocabulary.json")) {
            return List.of(JsonMapper.builder().build().readValue(in, String[].class));
        }
    }

    @ParameterizedTest
    @MethodSource("vocabulary")
    void vocabularyStaysUnchanged(String html) {
        assertThat(clean(html)).isEqualTo(html);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<script>alert(1)</script>",
            "<img src=x onerror=alert(1)>",
            "<img src=\"/media/a.jpg\" onerror=\"alert(1)\">",
            "<svg><script>alert(1)</script></svg>",
            "<svg onload=alert(1)>",
            "<math><mtext><table><mglyph><style><!--</style><img title=\"--&gt;&lt;img src=1 onerror=alert(1)&gt;\">",
            "<noscript><p title=\"</noscript><img src=x onerror=alert(1)>\">",
            "<a href=\"javascript:alert(1)\">x</a>",
            "<a href=\" JaVaScRiPt:alert(1)\">x</a>",
            "<a href=\"java\nscript:alert(1)\">x</a>",
            "<a href=\"java&#x09;script:alert(1)\">x</a>",
            "<a href=\"&#1;javascript:alert(1)\">x</a>",
            "<a href=\"data:text/html,alert(1)\">x</a>",
            "<a href=\"vbscript:alert(1)\">x</a>",
            "<img src=\"data:image/svg+xml,alert(1)\">",
            "<iframe src=\"https://example.com\">alert(1)</iframe>",
            "<iframe srcdoc=\"<script>alert(1)</script>\"></iframe>",
            "<p style=\"background:url(javascript:alert(1))\">x</p>",
            "<form action=\"javascript:alert(1)\"><button formaction=\"javascript:alert(1)\">x</button></form>",
            "<style>@import 'javascript:alert(1)'</style>",
            "<textarea><script>alert(1)</script></textarea>"
    })
    void dangerousMarkupIsRemoved(String html) {
        String clean = clean(html);
        assertThat(clean).doesNotContain("alert", "script", "onerror", "onload", "style", "data:");
        assertThat(clean(clean)).isEqualTo(clean);
    }

    @ParameterizedTest
    @ValueSource(strings = {"//evil.example/x", "/\\evil.example/x", "\\\\evil.example", "foo:bar", "1a:b", ""})
    void invalidLinksAreUnwrapped(String href) {
        assertThat(clean("<p><a href=\"" + href + "\">Text</a></p>")).isEqualTo("<p>Text</p>");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            <h1>A</h1><h6>B</h6>                                  | <h2>A</h2><h4>B</h4>
            <p><b>a</b><i>b</i><del>c</del></p>                   | <p><strong>a</strong><em>b</em><s>c</s></p>
            <div>eins</div><div>zwei</div>                        | <p>eins</p><p>zwei</p>
            <div><p>eins</p></div>                                | <p>eins</p>
            <p class="x" id="y" style="color:red">a</p>           | <p>a</p>
            <p><code class="language-x">a</code></p>              | <p><code>a</code></p>
            <pre><code class="evil language-x">a</code></pre>     | <pre><code>a</code></pre>
            <ol start="x"><li>a</li></ol>                         | <ol><li>a</li></ol>
            <p><font color="red">Text</font> bleibt</p>           | <p>Text bleibt</p>
            <a href="https://a.b" target="_blank" rel="x">a</a>   | <a href="https://a.b">a</a>
            <p data-align="justify">a</p>                         | <p>a</p>
            <ul data-align="center"><li>a</li></ul>               | <ul><li>a</li></ul>
            <p><span data-color="red">a</span></p>                | <p>a</p>
            <p><a href="/x" data-button="huge">a</a></p>          | <p><a href="/x">a</a></p>
            <div data-callout="evil">a</div>                      | <p>a</p>
            <div data-callout="evil"><p>a</p></div>               | <p>a</p>
            <figure><img src="/media/a.jpg"></figure>             | <img src="/media/a.jpg">
            <figure><figcaption>Text</figcaption></figure>        | <p>Text</p>
            <figure data-width="wide"><p>a</p></figure>           | <p>a</p>
            <figure data-width="huge"><img src="/media/a.jpg"><figcaption></figcaption></figure> | <img src="/media/a.jpg">
            <figure><a href="/x"><img src="/media/a.jpg"></a><figcaption>Ein <b>Bild</b></figcaption></figure> | <figure><img src="/media/a.jpg"><figcaption>Ein Bild</figcaption></figure>
            <figure><figure data-width="full"><img src="/media/a.jpg"></figure><figcaption>x</figcaption></figure> | <figure><img src="/media/a.jpg"><figcaption>x</figcaption></figure>
            """)
    void foreignMarkupIsReducedToTheVocabulary(String html, String expected) {
        assertThat(clean(html)).isEqualTo(expected);
    }

    @Test
    void formattingWhitespaceIsRemovedButTextKeepsItsSpaces() {
        assertThat(clean("<ul>\n  <li><p>a</p></li>\n</ul>\n\n<p><strong>a</strong> <em>b</em></p>\n"))
                .isEqualTo("<ul><li><p>a</p></li></ul><p><strong>a</strong> <em>b</em></p>");
        assertThat(clean("<div data-callout=\"info\">\n  <p>a</p>\n</div>\n"))
                .isEqualTo("<div data-callout=\"info\"><p>a</p></div>");
        assertThat(clean("<ul><li><strong>a</strong> <em>b</em></li></ul>"))
                .isEqualTo("<ul><li><strong>a</strong> <em>b</em></li></ul>");
        assertThat(clean("<pre><code>a\n\n  b</code></pre>")).isEqualTo("<pre><code>a\n\n  b</code></pre>");
    }

    @Test
    void textSeparatesBlocksAndHasNoMarkup() {
        assertThat(sanitizer.sanitize("<h2>Titel</h2><p>Ein <strong>Wort</strong></p>"
                + "<ul><li><p>a</p></li><li><p>b</p></li></ul>").text()).isEqualTo("Titel Ein Wort a b");
    }

    @Test
    void blankMeansNeitherTextNorImage() {
        assertThat(sanitizer.sanitize(null).blank()).isTrue();
        assertThat(sanitizer.sanitize("<p>&nbsp;</p><p><br></p>").blank()).isTrue();
        assertThat(sanitizer.sanitize("<script>x</script>").blank()).isTrue();
        assertThat(sanitizer.sanitize("<img src=\"/media/a.jpg\">").blank()).isFalse();
        assertThat(sanitizer.sanitize("<p>a</p>").blank()).isFalse();
    }
}
