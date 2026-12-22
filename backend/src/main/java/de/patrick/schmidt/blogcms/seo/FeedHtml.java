package de.patrick.schmidt.blogcms.seo;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.util.function.UnaryOperator;

/**
 * Gespeicherter Inhalt für den Volltext im RSS-Feed (ADR-024 Kapitel 7): Feedreader kennen die
 * Website nicht, daher werden Pfade wie {@code /media/…} absolut gemacht. Das HTML ist bereits
 * bereinigt (ADR-027).
 */
final class FeedHtml {

    private FeedHtml() {}

    /** @param absolute macht einen Pfad wie {@code /media/a.jpg} absolut */
    static String withAbsoluteUrls(String html, UnaryOperator<String> absolute) {
        Document doc = Jsoup.parseBodyFragment(html == null ? "" : html);
        doc.outputSettings().prettyPrint(false);
        for (String attribute : new String[]{"href", "src"}) {
            doc.select("[" + attribute + "^=/]").forEach(e -> e.attr(attribute, absolute.apply(e.attr(attribute))));
        }
        return doc.body().html();
    }
}
