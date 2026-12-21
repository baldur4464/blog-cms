package de.patrick.schmidt.blogcms.content;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reduziert HTML auf das erlaubte Vokabular (ADR-027 Kapitel 3 und 4). Jeder Inhalt läuft vor
 * dem Speichern hier durch; der Editor im Admin ist keine Sicherheitsgrenze.
 *
 * <p>Das Vokabular muss zum Schema des Editors passen
 * ({@code frontend/src/components/editor/extensions.ts}); die gemeinsame Beispieldatei
 * {@code content/vocabulary.json} prüft beide Seiten.
 */
@Component
public class HtmlContentSanitizer {

    /** Werden samt Inhalt entfernt; bei allen anderen unbekannten Elementen bleibt der Text erhalten. */
    private static final String DROP_WITH_CONTENT = "script, style, iframe, object, embed, noscript, noembed, "
            + "noframes, template, svg, math, textarea, select, title, xmp, plaintext";

    /** Gleichbedeutende Elemente auf die kanonische Form. H1 ist dem Titel vorbehalten. */
    private static final Map<String, String> ALIASES = Map.of(
            "b", "strong", "i", "em", "del", "s", "strike", "s",
            "h1", "h2", "h5", "h4", "h6", "h4");

    private static final Safelist VOCABULARY = new Safelist()
            .addTags("p", "br", "h2", "h3", "h4", "strong", "em", "s", "code", "pre", "a", "ul", "ol", "li",
                    "blockquote", "hr", "img", "table", "thead", "tbody", "tr", "th", "td")
            .addAttributes("a", "href")
            .addAttributes("img", "src", "alt")
            .addAttributes("code", "class")
            .addAttributes("ol", "start")
            .addAttributes("th", "colspan", "rowspan")
            .addAttributes("td", "colspan", "rowspan");

    private static final Set<String> LINK_SCHEMES = Set.of("http", "https", "mailto", "tel");
    private static final Set<String> IMAGE_SCHEMES = Set.of("http", "https");

    private static final Pattern SCHEME = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.-]*):");
    private static final Pattern LANGUAGE_CLASS = Pattern.compile("language-[A-Za-z0-9_+#.-]{1,40}");
    private static final Pattern NUMBER = Pattern.compile("[0-9]{1,6}");

    /** Elemente, in denen reiner Leerraum zwischen Blöcken nur Quelltext-Formatierung ist. */
    private static final Set<String> STRUCTURAL = Set.of(
            "body", "table", "thead", "tbody", "tr", "th", "td", "ul", "ol", "li", "blockquote");
    private static final Set<String> BLOCKS = Set.of(
            "p", "h2", "h3", "h4", "pre", "ul", "ol", "li", "blockquote", "hr", "img",
            "table", "thead", "tbody", "tr", "th", "td");

    public SanitizedHtml sanitize(String html) {
        Document dirty = Jsoup.parseBodyFragment(html == null ? "" : html);
        dirty.select(DROP_WITH_CONTENT).remove();
        ALIASES.forEach((from, to) -> dirty.body().select(from).tagName(to));
        // Sonst würden die Texte benachbarter <div> zusammenlaufen
        dirty.body().select("div").forEach(div -> {
            if (div.children().stream().noneMatch(Element::isBlock)) {
                div.tagName("p");
            }
        });

        Document clean = new Cleaner(VOCABULARY).clean(dirty);
        clean.outputSettings().prettyPrint(false).escapeMode(Entities.EscapeMode.base);
        Element body = clean.body();
        body.select("a").forEach(HtmlContentSanitizer::link);
        body.select("img").forEach(HtmlContentSanitizer::image);
        body.select("code").forEach(HtmlContentSanitizer::code);
        body.select("ol").forEach(e -> number(e, "start"));
        body.select("th, td").forEach(e -> {
            number(e, "colspan");
            number(e, "rowspan");
        });
        removeFormattingWhitespace(body);

        String text = body.text().replace('\u00a0', ' ').strip();
        return new SanitizedHtml(body.html(), text, text.isEmpty() && body.selectFirst("img") == null);
    }

    private static void link(Element a) {
        String url = safeUrl(a.attr("href"), LINK_SCHEMES);
        if (url == null) {
            a.unwrap();
        } else {
            a.attr("href", url);
        }
    }

    /** Bilder kommen aus der Medienbibliothek oder von einer absoluten http(s)-Adresse. */
    private static void image(Element img) {
        String url = safeUrl(img.attr("src"), IMAGE_SCHEMES);
        if (url == null || !(url.startsWith("/media/") || SCHEME.matcher(url).find())) {
            img.remove();
        } else {
            img.attr("src", url);
        }
    }

    private static void code(Element code) {
        boolean block = code.parent() != null && code.parent().normalName().equals("pre");
        if (!block || !LANGUAGE_CLASS.matcher(code.attr("class")).matches()) {
            code.removeAttr("class");
        }
    }

    /** Nur Zahlen; der Standardwert 1 entfällt. */
    private static void number(Element e, String attribute) {
        String value = e.attr(attribute).strip();
        if (!NUMBER.matcher(value).matches() || Integer.parseInt(value) == 1) {
            e.removeAttr(attribute);
        } else {
            e.attr(attribute, value);
        }
    }

    /** @return die URL oder {@code null}, wenn sie nicht erlaubt ist */
    private static String safeUrl(String raw, Set<String> schemes) {
        // Browser ignorieren Steuerzeichen („java\nscript:“) und lesen \ wie /
        String url = raw.replaceAll("\\p{Cntrl}", "").strip();
        if (url.isEmpty() || url.replace('\\', '/').startsWith("//")) {
            return null;
        }
        Matcher scheme = SCHEME.matcher(url);
        if (scheme.find()) {
            return schemes.contains(scheme.group(1).toLowerCase(Locale.ROOT)) ? url : null;
        }
        // Doppelpunkt vor dem ersten Trenner: kein gültiger relativer Pfad
        return url.split("[/?#]", 2)[0].contains(":") ? null : url;
    }

    /** Zeilenumbrüche zwischen Blöcken (Quelltext-Ansicht) gehören nicht zum Inhalt. */
    private static void removeFormattingWhitespace(Element body) {
        for (Element parent : body.getAllElements()) {
            if (!STRUCTURAL.contains(parent.normalName())) {
                continue;
            }
            for (TextNode text : parent.textNodes()) {
                if (text.isBlank() && isBlockOrEdge(text.previousSibling()) && isBlockOrEdge(text.nextSibling())) {
                    text.remove();
                }
            }
        }
    }

    private static boolean isBlockOrEdge(Node node) {
        return node == null || node instanceof Element e && BLOCKS.contains(e.normalName());
    }
}
