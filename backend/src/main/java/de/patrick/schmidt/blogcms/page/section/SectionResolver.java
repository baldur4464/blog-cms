package de.patrick.schmidt.blogcms.page.section;

import de.patrick.schmidt.blogcms.category.CategoryTranslation;
import de.patrick.schmidt.blogcms.category.CategoryTranslationRepository;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.link.LinkResolver;
import de.patrick.schmidt.blogcms.link.LinkTarget;
import de.patrick.schmidt.blogcms.link.LinkType;
import de.patrick.schmidt.blogcms.link.ResolvedLink;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.media.MediaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bereitet gespeicherte Sektionen für die Public API auf (ADR-020 Kapitel 4 „Auflösung"):
 * <ul>
 *   <li>{@code xMediaId} → zusätzlich {@code x} = Medium oder {@code null} (gelöscht)</li>
 *   <li>{@code xMediaIds} → zusätzlich {@code xs} = Liste vorhandener Medien</li>
 *   <li>{@code xId} (Kategorie) → zusätzlich {@code x} = { id, slug, name } oder {@code null}</li>
 *   <li>Link-Felder → {@link ResolvedLink} der Locale oder {@code null}, wenn das Ziel dort fehlt</li>
 * </ul>
 * Sektionen unbekannten Typs (z. B. nach Entfernen eines Typs) werden ausgelassen.
 */
@Component
@RequiredArgsConstructor
public class SectionResolver {

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private final MediaRepository mediaRepository;
    private final CategoryTranslationRepository categoryTranslationRepository;
    private final LocaleService localeService;

    public List<PageSection> resolve(List<PageSection> sections, String locale, LinkResolver.Context links) {
        Map<UUID, Media> media = loadMedia(sections);
        Resolution resolution = new Resolution(media, links, locale);
        List<PageSection> result = new ArrayList<>();
        for (PageSection s : sections) {
            SectionType.fromKey(s.type()).ifPresent(type -> {
                JsonNode data = s.data() != null && s.data().isObject() ? s.data().deepCopy() : NODES.objectNode();
                resolution.object(type.fields(), (ObjectNode) data);
                result.add(new PageSection(s.id(), s.type(), s.anchor(), data));
            });
        }
        return result;
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private Map<UUID, Media> loadMedia(List<PageSection> sections) {
        Set<UUID> ids = new HashSet<>();
        for (PageSection s : sections) {
            SectionType.fromKey(s.type()).ifPresent(type -> collectMedia(type.fields(), s.data(), ids));
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return mediaRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Media::getId, Function.identity()));
    }

    private static void collectMedia(List<FieldSpec> specs, JsonNode node, Set<UUID> ids) {
        if (node == null || !node.isObject()) {
            return;
        }
        for (FieldSpec spec : specs) {
            JsonNode value = node.get(spec.name());
            if (value == null || value.isNull()) {
                continue;
            }
            switch (spec.kind()) {
                case MEDIA -> parseUuid(value).ifPresent(ids::add);
                case MEDIA_LIST -> value.values().forEach(v -> parseUuid(v).ifPresent(ids::add));
                case OBJECT -> collectMedia(spec.fields(), value, ids);
                case LIST -> value.values().forEach(item -> collectMedia(spec.fields(), item, ids));
                default -> { }
            }
        }
    }

    private static Optional<UUID> parseUuid(JsonNode node) {
        if (node == null || !node.isString()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(node.stringValue()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Name des ergänzten Feldes: {@code imageMediaId → image}, {@code imageMediaIds → images}, {@code categoryId → category}. */
    static String resolvedName(String name) {
        if (name.endsWith("MediaIds")) {
            return name.substring(0, name.length() - "MediaIds".length()) + "s";
        }
        if (name.endsWith("MediaId")) {
            return name.substring(0, name.length() - "MediaId".length());
        }
        if (name.endsWith("Id")) {
            return name.substring(0, name.length() - "Id".length());
        }
        return name + "Resolved";
    }

    private final class Resolution {

        private final Map<UUID, Media> media;
        private final LinkResolver.Context links;
        private final String locale;

        private Resolution(Map<UUID, Media> media, LinkResolver.Context links, String locale) {
            this.media = media;
            this.links = links;
            this.locale = locale;
        }

        void object(List<FieldSpec> specs, ObjectNode node) {
            for (FieldSpec spec : specs) {
                JsonNode value = node.get(spec.name());
                switch (spec.kind()) {
                    case MEDIA -> node.set(resolvedName(spec.name()),
                            parseUuid(value).map(media::get).map(Resolution::mediaNode).orElse(NODES.nullNode()));
                    case MEDIA_LIST -> {
                        ArrayNode list = NODES.arrayNode();
                        if (value != null && value.isArray()) {
                            value.values().forEach(v -> parseUuid(v).map(media::get).map(Resolution::mediaNode).ifPresent(list::add));
                        }
                        node.set(resolvedName(spec.name()), list);
                    }
                    case CATEGORY -> node.set(resolvedName(spec.name()),
                            parseUuid(value).flatMap(this::category).orElse(NODES.nullNode()));
                    case LINK -> {
                        if (value != null && value.isObject()) {
                            node.set(spec.name(), links.resolve(toTarget(value))
                                    .map(Resolution::linkNode).orElse(NODES.nullNode()));
                        }
                    }
                    case OBJECT -> {
                        if (value != null && value.isObject()) {
                            object(spec.fields(), (ObjectNode) value);
                        }
                    }
                    case LIST -> {
                        if (value != null && value.isArray()) {
                            value.values().forEach(item -> {
                                if (item.isObject()) {
                                    object(spec.fields(), (ObjectNode) item);
                                }
                            });
                        }
                    }
                    default -> { }
                }
            }
        }

        private Optional<JsonNode> category(UUID categoryId) {
            String def = localeService.getDefaultLocale().toLanguageTag();
            return categoryTranslationRepository.findByCategory_IdAndLocale(categoryId, locale)
                    .or(() -> categoryTranslationRepository.findByCategory_IdAndLocale(categoryId, def))
                    .map(Resolution::categoryNode);
        }

        private static JsonNode categoryNode(CategoryTranslation tr) {
            ObjectNode n = NODES.objectNode();
            n.put("id", tr.getCategory().getId().toString());
            n.put("slug", tr.getSlug());
            n.put("name", tr.getName());
            return n;
        }

        private static JsonNode mediaNode(Media m) {
            ObjectNode n = NODES.objectNode();
            n.put("id", m.getId().toString());
            n.put("url", m.getUrl());
            n.put("mimeType", m.getMimeType());
            // ADR-021 Kapitel 7: einheitliches Medienobjekt
            n.put("width", m.getWidth());
            n.put("height", m.getHeight());
            n.put("alt", m.getAltText());
            n.put("caption", m.getCaption());
            ObjectNode variants = n.putObject("variants");
            m.getVariants().forEach((name, v) -> {
                ObjectNode variant = variants.putObject(name);
                variant.put("url", v.url());
                variant.put("width", v.width());
                variant.put("height", v.height());
                variant.put("size", v.size());
            });
            return n;
        }

        private static JsonNode linkNode(ResolvedLink link) {
            ObjectNode n = NODES.objectNode();
            n.put("type", link.type().name());
            if (link.slug() != null) n.put("slug", link.slug());
            if (link.anchor() != null) n.put("anchor", link.anchor());
            if (link.url() != null) n.put("url", link.url());
            return n;
        }

        private static LinkTarget toTarget(JsonNode node) {
            LinkType type;
            try {
                type = LinkType.valueOf(node.path("type").asString(""));
            } catch (IllegalArgumentException e) {
                return null;
            }
            return new LinkTarget(type,
                    parseUuid(node.get("pageGroupId")).orElse(null),
                    parseUuid(node.get("categoryId")).orElse(null),
                    text(node.get("url")),
                    text(node.get("anchor")));
        }

        private static String text(JsonNode node) {
            return node == null || node.isNull() ? null : node.asString();
        }
    }
}
