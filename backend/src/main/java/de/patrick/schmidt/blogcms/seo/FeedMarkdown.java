package de.patrick.schmidt.blogcms.seo;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Markdown → HTML, ausschließlich für den Volltext im RSS-Feed (ADR-024 Kapitel 7; die API
 * liefert weiter Markdown, ADR-007). Rohes HTML im Markdown wird maskiert, unsichere URLs
 * entschärft, relative Links und Bilder ({@code /media/…}) absolut gemacht.
 */
@Component
class FeedMarkdown {

    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create(), StrikethroughExtension.create());
    private final Parser parser = Parser.builder().extensions(EXTENSIONS).build();

    /** @param absolute macht einen Pfad wie {@code /media/a.jpg} absolut */
    String toHtml(String markdown, UnaryOperator<String> absolute) {
        HtmlRenderer renderer = HtmlRenderer.builder()
                .extensions(EXTENSIONS)
                .escapeHtml(true)
                .sanitizeUrls(true)
                .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                    String key = node instanceof Image ? "src" : node instanceof Link ? "href" : null;
                    String value = key == null ? null : attributes.get(key);
                    if (value != null && value.startsWith("/") && !value.startsWith("//")) {
                        attributes.put(key, absolute.apply(value));
                    }
                })
                .build();
        return renderer.render(parser.parse(markdown == null ? "" : markdown));
    }
}
