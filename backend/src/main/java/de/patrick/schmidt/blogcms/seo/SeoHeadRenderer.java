package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.seo.dto.SeoHead;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Schreibt einen {@link SeoHead} in das {@code index.html} eines Themes (ADR-024 Kapitel 5):
 * Tags an der Marke {@code <!--blog-cms:head-->} (fehlt sie: vor {@code </head>}),
 * {@code <html lang>} und den SeoHead als JSON für das erste Rendern im Theme.
 * <p>
 * Gleiche Tags wie {@code applySeoHead} im Theme-Kit; alle tragen {@code data-seo}, damit das
 * Theme sie bei Navigation ersetzen kann. Werte werden HTML-escaped, JSON wird gegen
 * {@code </script>} abgesichert. JSON-Datenblöcke führen keinen Code aus und brauchen daher
 * keinen CSP-Hash.
 */
@Component
@RequiredArgsConstructor
public class SeoHeadRenderer {

    public static final String MARKER = "<!--blog-cms:head-->";
    /** ID des eingebetteten JSON, siehe {@code SEO_EMBED_ID} im Theme-Kit. */
    public static final String EMBED_ID = "blog-cms-seo";

    private static final Pattern HEAD_END = Pattern.compile("</head\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_TAG = Pattern.compile("<html\\b([^>]*)>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LANG_ATTR = Pattern.compile("\\slang\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)",
            Pattern.CASE_INSENSITIVE);

    private final JsonMapper jsonMapper;

    /** HTML mit eingesetzten Tags; unverändert, wenn weder Marke noch {@code </head>} vorkommen. */
    public String inject(String html, SeoHead head) {
        String tags = render(head);
        String result;
        int marker = html.indexOf(MARKER);
        if (marker >= 0) {
            result = html.substring(0, marker) + tags + html.substring(marker + MARKER.length());
        } else {
            Matcher end = HEAD_END.matcher(html);
            if (!end.find()) {
                return html;
            }
            result = html.substring(0, end.start()) + tags + html.substring(end.start());
        }
        return head.locale() == null ? result : withLang(result, head.locale());
    }

    /** Tags für {@code <head>}, eine Zeile je Tag. */
    String render(SeoHead head) {
        StringBuilder out = new StringBuilder();
        if (head.title() != null) {
            out.append("<title data-seo>").append(text(head.title())).append("</title>\n");
        }
        meta(out, "name", "description", head.description());
        meta(out, "name", "robots", head.robots());
        if (head.canonical() != null) {
            link(out, "rel", "canonical", "href", head.canonical());
        }
        if (head.alternates() != null) {
            head.alternates().forEach(a -> link(out, "rel", "alternate", "hreflang", a.hreflang(), "href", a.href()));
        }
        if (head.feeds() != null) {
            head.feeds().forEach(f -> link(out, "rel", "alternate", "type", "application/rss+xml",
                    "title", f.title(), "href", f.href()));
        }
        SeoHead.OpenGraph og = head.openGraph();
        if (og != null) {
            meta(out, "property", "og:type", og.type());
            meta(out, "property", "og:title", og.title());
            meta(out, "property", "og:description", og.description());
            meta(out, "property", "og:url", og.url());
            meta(out, "property", "og:site_name", og.siteName());
            meta(out, "property", "og:locale", og.locale());
            if (og.localeAlternates() != null) {
                og.localeAlternates().forEach(l -> meta(out, "property", "og:locale:alternate", l));
            }
            if (og.image() != null && og.image().url() != null) {
                meta(out, "property", "og:image", og.image().url());
                meta(out, "property", "og:image:width", og.image().width());
                meta(out, "property", "og:image:height", og.image().height());
                meta(out, "property", "og:image:alt", og.image().alt());
            }
            meta(out, "property", "article:published_time", og.publishedTime());
            meta(out, "property", "article:modified_time", og.modifiedTime());
        }
        if (head.twitter() != null) {
            meta(out, "name", "twitter:card", head.twitter().card());
        }
        if (head.jsonLd() != null) {
            for (Map<String, Object> ld : head.jsonLd()) {
                out.append("<script type=\"application/ld+json\" data-seo>").append(json(ld)).append("</script>\n");
            }
        }
        out.append("<script id=\"").append(EMBED_ID).append("\" type=\"application/json\">")
                .append(json(head)).append("</script>\n");
        return out.toString();
    }

    private static void meta(StringBuilder out, String attr, String key, Object content) {
        if (content == null || content.toString().isEmpty()) {
            return;
        }
        out.append("<meta ").append(attr).append("=\"").append(attribute(key)).append("\" content=\"")
                .append(attribute(content.toString())).append("\" data-seo>\n");
    }

    private static void link(StringBuilder out, String... attrs) {
        out.append("<link");
        for (int i = 0; i + 1 < attrs.length; i += 2) {
            if (attrs[i + 1] != null) {
                out.append(' ').append(attrs[i]).append("=\"").append(attribute(attrs[i + 1])).append('"');
            }
        }
        out.append(" data-seo>\n");
    }

    /** JSON für {@code <script>}: {@code <} maskiert, damit weder {@code </script>} noch {@code <!--} das Element beenden. */
    private String json(Object value) {
        return jsonMapper.writeValueAsString(value)
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026")
                .replace("\u2028", "\\u2028")
                .replace("\u2029", "\\u2029");
    }

    static String withLang(String html, String locale) {
        Matcher m = HTML_TAG.matcher(html);
        if (!m.find()) {
            return html;
        }
        String attrs = LANG_ATTR.matcher(m.group(1)).replaceAll("");
        String tag = "<html lang=\"" + attribute(locale) + "\"" + attrs + ">";
        return html.substring(0, m.start()) + tag + html.substring(m.end());
    }

    static String text(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String attribute(String value) {
        return text(value).replace("\"", "&quot;").replace("'", "&#39;");
    }
}
