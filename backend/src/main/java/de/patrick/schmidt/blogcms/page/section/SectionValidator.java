package de.patrick.schmidt.blogcms.page.section;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.config.PageProperties;
import de.patrick.schmidt.blogcms.content.HtmlContentSanitizer;
import de.patrick.schmidt.blogcms.content.SanitizedHtml;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import de.patrick.schmidt.blogcms.link.LinkTarget;
import de.patrick.schmidt.blogcms.link.LinkType;
import de.patrick.schmidt.blogcms.link.LinkValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.*;

/**
 * Validiert Sektionen gegen die {@link SectionType}-Registry (ADR-020 Kapitel 4).
 * Sammelt alle Fehler mit Feldpfad (z. B. {@code sections[2].data.title}) sowie alle
 * Verweise auf andere Inhalte, deren Existenz der Aufrufer anschließend prüft.
 */
@Component
@RequiredArgsConstructor
public class SectionValidator {

    private final PageProperties pageProperties;
    private final HtmlContentSanitizer htmlSanitizer;

    /**
     * @return die Sektionen mit vergebenen IDs, normalisierter Sprungmarke und bereinigtem HTML (ADR-027)
     */
    public List<PageSection> validate(List<PageSection> sections, FieldViolations violations, ContentReferences refs) {
        if (sections == null) {
            return List.of();
        }
        if (sections.size() > pageProperties.getMaxSections()) {
            violations.add("sections", FieldViolations.SIZE, "error.field.size", 0, pageProperties.getMaxSections());
            return sections;
        }

        Set<String> anchors = new HashSet<>();
        Set<UUID> ids = new HashSet<>();
        Map<String, String> anchorLinks = new LinkedHashMap<>();
        List<PageSection> result = new ArrayList<>(sections.size());

        for (int i = 0; i < sections.size(); i++) {
            String path = "sections[" + i + "]";
            PageSection section = sections.get(i);
            if (section == null) {
                violations.add(path, FieldViolations.NOT_NULL, "error.field.required");
                continue;
            }

            UUID id = section.id() != null ? section.id() : UUID.randomUUID();
            if (!ids.add(id)) {
                violations.add(path + ".id", FieldViolations.DUPLICATE, "error.field.duplicate", id);
            }

            String anchor = section.anchor() == null || section.anchor().isBlank() ? null : section.anchor().trim();
            if (anchor != null && LinkValidator.validateAnchor(anchor, path + ".anchor", violations)
                    && !anchors.add(anchor)) {
                violations.add(path + ".anchor", FieldViolations.DUPLICATE, "error.field.duplicate", anchor);
            }

            JsonNode data = section.data() == null || section.data().isNull()
                    ? JsonNodeFactory.instance.objectNode() : section.data().deepCopy();

            Optional<SectionType> type = SectionType.fromKey(section.type());
            if (type.isEmpty()) {
                if (section.type() == null || section.type().isBlank()) {
                    violations.add(path + ".type", FieldViolations.NOT_BLANK, "error.field.required");
                } else {
                    violations.add(path + ".type", FieldViolations.ENUM_INVALID, "error.field.enumInvalid",
                            String.join(", ", SectionType.keys()));
                }
            } else {
                new Walk(violations, refs, anchorLinks, htmlSanitizer).object(type.get().fields(), data, path + ".data");
            }

            result.add(new PageSection(id, section.type(), anchor, data));
        }

        // ANCHOR-Links müssen auf eine Sprungmarke derselben Seite zeigen
        anchorLinks.forEach((path, anchor) -> {
            if (!anchors.contains(anchor)) {
                violations.add(path, FieldViolations.NOT_FOUND, "error.field.anchorNotFound", anchor);
            }
        });
        return result;
    }

    /** Rekursiver Abgleich der Daten mit den {@link FieldSpec}s. */
    private record Walk(FieldViolations v, ContentReferences refs, Map<String, String> anchorLinks,
                        HtmlContentSanitizer htmlSanitizer) {

        void object(List<FieldSpec> specs, JsonNode node, String path) {
            if (!node.isObject()) {
                v.add(path, FieldViolations.TYPE_MISMATCH, "error.field.typeMismatch", "object");
                return;
            }
            Set<String> known = new HashSet<>();
            specs.forEach(s -> known.add(s.name()));
            for (String name : node.propertyNames()) {
                if (!known.contains(name)) {
                    v.add(path + "." + name, FieldViolations.UNKNOWN_FIELD, "error.field.unknown");
                }
            }
            for (FieldSpec spec : specs) {
                if (spec.kind() == FieldKind.HTML) {
                    sanitize(spec, (ObjectNode) node);
                }
                field(spec, node.get(spec.name()), path + "." + spec.name());
            }
        }

        /** Ersetzt HTML durch die bereinigte Fassung; ohne Text und Bild gilt das Feld als leer. */
        private void sanitize(FieldSpec spec, ObjectNode node) {
            JsonNode value = node.get(spec.name());
            if (value != null && value.isString()) {
                SanitizedHtml clean = htmlSanitizer.sanitize(value.stringValue());
                node.put(spec.name(), clean.blank() ? "" : clean.html());
            }
        }

        void field(FieldSpec spec, JsonNode value, String path) {
            if (value == null || value.isNull()) {
                if (spec.required()) {
                    v.add(path, FieldViolations.NOT_NULL, "error.field.required");
                }
                return;
            }
            switch (spec.kind()) {
                case TEXT, HTML -> text(spec, value, path);
                case MEDIA -> uuid(value, path).ifPresent(id -> refs.media(path, id));
                case CATEGORY -> uuid(value, path).ifPresent(id -> refs.category(path, id));
                case MEDIA_LIST -> {
                    if (array(spec, value, path)) {
                        for (int j = 0; j < value.size(); j++) {
                            String itemPath = path + "[" + j + "]";
                            uuid(value.get(j), itemPath).ifPresent(id -> refs.media(itemPath, id));
                        }
                    }
                }
                case LINK -> link(value, path);
                case ENUM -> {
                    if (!value.isString() || !spec.values().contains(value.stringValue())) {
                        v.add(path, FieldViolations.ENUM_INVALID, "error.field.enumInvalid", String.join(", ", spec.values()));
                    }
                }
                case INTEGER -> {
                    if (!value.isIntegralNumber() || !value.canConvertToInt()) {
                        v.add(path, FieldViolations.TYPE_MISMATCH, "error.field.typeMismatch", "integer");
                    } else if (value.intValue() < spec.min() || value.intValue() > spec.max()) {
                        v.add(path, FieldViolations.SIZE, "error.field.range", spec.min(), spec.max());
                    }
                }
                case OBJECT -> object(spec.fields(), value, path);
                case LIST -> {
                    if (array(spec, value, path)) {
                        for (int j = 0; j < value.size(); j++) {
                            object(spec.fields(), value.get(j), path + "[" + j + "]");
                        }
                    }
                }
            }
        }

        private void text(FieldSpec spec, JsonNode value, String path) {
            if (!value.isString()) {
                v.add(path, FieldViolations.TYPE_MISMATCH, "error.field.typeMismatch", "string");
                return;
            }
            String s = value.stringValue();
            if (spec.required() && s.isBlank()) {
                v.add(path, FieldViolations.NOT_BLANK, "error.field.required");
            } else if (spec.max() != null && s.length() > spec.max()) {
                v.add(path, FieldViolations.SIZE, "error.field.size", spec.required() ? 1 : 0, spec.max());
            }
        }

        private boolean array(FieldSpec spec, JsonNode value, String path) {
            if (!value.isArray()) {
                v.add(path, FieldViolations.TYPE_MISMATCH, "error.field.typeMismatch", "array");
                return false;
            }
            if (value.size() < spec.min() || value.size() > spec.max()) {
                v.add(path, FieldViolations.SIZE, "error.field.size", spec.min(), spec.max());
                return false;
            }
            return true;
        }

        private Optional<UUID> uuid(JsonNode value, String path) {
            if (value != null && value.isString()) {
                try {
                    return Optional.of(UUID.fromString(value.stringValue()));
                } catch (IllegalArgumentException ignored) {
                    // fällt auf den Fehler unten durch
                }
            }
            v.add(path, FieldViolations.PATTERN, "error.field.uuid");
            return Optional.empty();
        }

        private void link(JsonNode value, String path) {
            if (!value.isObject()) {
                v.add(path, FieldViolations.TYPE_MISMATCH, "error.field.typeMismatch", "object");
                return;
            }
            Set<String> allowedFields = Set.of("type", "pageGroupId", "categoryId", "url", "anchor");
            for (String name : value.propertyNames()) {
                if (!allowedFields.contains(name)) {
                    v.add(path + "." + name, FieldViolations.UNKNOWN_FIELD, "error.field.unknown");
                }
            }

            LinkType type = null;
            JsonNode typeNode = value.get("type");
            if (typeNode != null && !typeNode.isNull()) {
                try {
                    type = LinkType.valueOf(typeNode.asString());
                } catch (IllegalArgumentException e) {
                    v.add(path + ".type", FieldViolations.ENUM_INVALID, "error.field.enumInvalid",
                            LinkType.SECTION_TYPES.toString());
                    return;
                }
            }
            UUID pageGroupId = optionalUuid(value.get("pageGroupId"), path + ".pageGroupId");
            UUID categoryId = optionalUuid(value.get("categoryId"), path + ".categoryId");
            LinkTarget target = new LinkTarget(type, pageGroupId, categoryId,
                    optionalString(value.get("url")), optionalString(value.get("anchor")));

            FieldViolations local = new FieldViolations();
            LinkValidator.validate(target, path, LinkType.SECTION_TYPES, local, refs);
            local.list().forEach(x -> v.add(x.field(), x.code(), x.messageKey(), x.args()));
            if (local.isEmpty() && type == LinkType.ANCHOR) {
                anchorLinks.put(path + ".anchor", target.anchor());
            }
        }

        private UUID optionalUuid(JsonNode node, String path) {
            if (node == null || node.isNull()) {
                return null;
            }
            return uuid(node, path).orElse(null);
        }

        private static String optionalString(JsonNode node) {
            return node == null || node.isNull() ? null : node.asString();
        }
    }
}
