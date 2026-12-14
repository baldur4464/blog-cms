package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.seo.RouteTemplates;
import de.patrick.schmidt.blogcms.seo.RouteType;
import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.page.section.SectionType;
import de.patrick.schmidt.blogcms.system.CmsVersion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Prüft {@code theme.json} (ADR-023 Kapitel 4). Arbeitet auf dem JSON-Baum, damit falsche
 * Typen als Feldfehler gemeldet werden statt als Parse-Fehler. Feldpfade beginnen mit
 * {@code manifest.}, Codes nach ADR-023 Kapitel 5.
 */
@Component
@RequiredArgsConstructor
public class ThemeManifestValidator {

    public static final String MANIFEST_INVALID = "THEME_MANIFEST_INVALID";
    public static final String INCOMPATIBLE = "THEME_INCOMPATIBLE";

    /** Unterstützte Versionen der Public API. */
    public static final Set<String> API_VERSIONS = Set.of("v1");
    /** Routen, die ein Theme deklarieren kann (ADR-024 Kapitel 3). */
    public static final Set<String> ROUTE_KEYS = Set.of("home", "page", "blog", "post", "category");

    static final Pattern ID = Pattern.compile("[a-z0-9-]{2,50}");
    private static final Pattern LOCATION_KEY = Pattern.compile("[a-z0-9-]{1,50}");
    private static final Pattern HTTP_URL = Pattern.compile("https?://\\S{1,490}");
    private static final int MAX_LOCATIONS = 10;

    static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final CmsVersion cmsVersion;

    /** Liefert das Manifest, wenn keine Fehler gefunden wurden; sonst {@code null} (Fehler in {@code v}). */
    public ThemeManifest validate(JsonNode root, FieldViolations v) {
        if (root == null || !root.isObject()) {
            v.add("manifest", MANIFEST_INVALID, "error.theme.manifestNotObject");
            return null;
        }
        int before = v.list().size();

        String id = text(root, "id");
        if (id == null || !ID.matcher(id).matches()) {
            v.add("manifest.id", MANIFEST_INVALID, "error.theme.manifest.id");
        }
        String name = text(root, "name");
        if (name == null || name.isBlank() || name.length() > 100) {
            v.add("manifest.name", MANIFEST_INVALID, "error.theme.manifest.name");
        }
        String version = text(root, "version");
        if (!SemVer.isValid(version)) {
            v.add("manifest.version", MANIFEST_INVALID, "error.theme.manifest.version");
        }
        optionalText(root, "description", 1000, v);
        optionalText(root, "license", 100, v);
        optionalUrl(root, "homepage", "manifest.homepage", v);
        JsonNode author = root.get("author");
        if (author != null && !author.isNull()) {
            if (!author.isObject()) {
                v.add("manifest.author", MANIFEST_INVALID, "error.theme.manifest.author");
            } else {
                String authorName = text(author, "name");
                if (author.has("name") && (authorName == null || authorName.length() > 100)) {
                    v.add("manifest.author.name", MANIFEST_INVALID, "error.theme.manifest.text", 100);
                }
                optionalUrl(author, "url", "manifest.author.url", v);
            }
        }

        validateRequires(root.get("requires"), v);
        validateMenuLocations(root.get("menuLocations"), v);
        validateSectionTypes(root.get("sectionTypes"), v);
        validateRoutes(root.get("routes"), v);

        if (v.list().size() > before) {
            return null;
        }
        return JSON.treeToValue(root, ThemeManifest.class);
    }

    private void validateRequires(JsonNode requires, FieldViolations v) {
        if (requires == null || !requires.isObject()) {
            v.add("manifest.requires.api", MANIFEST_INVALID, "error.theme.manifest.requiresApi", String.join(", ", API_VERSIONS));
            return;
        }
        String api = text(requires, "api");
        if (api == null) {
            v.add("manifest.requires.api", MANIFEST_INVALID, "error.theme.manifest.requiresApi", String.join(", ", API_VERSIONS));
        } else if (!API_VERSIONS.contains(api)) {
            v.add("manifest.requires.api", INCOMPATIBLE, "error.theme.apiUnsupported", api, String.join(", ", API_VERSIONS));
        }
        JsonNode cmsNode = requires.get("cms");
        if (cmsNode == null || cmsNode.isNull()) {
            return;
        }
        String range = cmsNode.isString() ? cmsNode.stringValue() : null;
        if (range == null || !SemVer.isValidRange(range)) {
            v.add("manifest.requires.cms", MANIFEST_INVALID, "error.theme.manifest.requiresCms");
            return;
        }
        // Unbekannte CMS-Version (Entwicklung ohne gebautes JAR) → nicht prüfbar
        cmsVersion.semVer().ifPresent(current -> {
            if (!current.satisfies(range)) {
                v.add("manifest.requires.cms", INCOMPATIBLE, "error.theme.cmsIncompatible", range, current.toString());
            }
        });
    }

    private void validateMenuLocations(JsonNode node, FieldViolations v) {
        if (node == null || !node.isArray() || node.size() > MAX_LOCATIONS) {
            v.add("manifest.menuLocations", MANIFEST_INVALID, "error.theme.manifest.menuLocations", MAX_LOCATIONS);
            return;
        }
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < node.size(); i++) {
            JsonNode loc = node.get(i);
            String path = "manifest.menuLocations[" + i + "]";
            String key = loc.isObject() ? text(loc, "key") : null;
            if (key == null || !LOCATION_KEY.matcher(key).matches()) {
                v.add(path + ".key", MANIFEST_INVALID, "error.theme.manifest.menuLocationKey");
            } else if (!keys.add(key)) {
                v.add(path + ".key", MANIFEST_INVALID, "error.theme.manifest.duplicate", key);
            }
            JsonNode label = loc.isObject() ? loc.get("label") : null;
            if (label != null && !label.isNull()) {
                boolean valid = label.isObject() && label.properties().stream()
                        .allMatch(e -> e.getValue().isString() && e.getValue().stringValue().length() <= 100);
                if (!valid) {
                    v.add(path + ".label", MANIFEST_INVALID, "error.theme.manifest.label");
                }
            }
        }
    }

    private void validateSectionTypes(JsonNode node, FieldViolations v) {
        if (node == null || !node.isArray()) {
            v.add("manifest.sectionTypes", MANIFEST_INVALID, "error.theme.manifest.sectionTypes");
            return;
        }
        List<String> known = SectionType.keys();
        for (int i = 0; i < node.size(); i++) {
            JsonNode type = node.get(i);
            if (!type.isString() || !known.contains(type.stringValue())) {
                v.add("manifest.sectionTypes[" + i + "]", MANIFEST_INVALID, "error.theme.manifest.sectionTypeUnknown",
                        type.isString() ? type.stringValue() : type.toString(), String.join(", ", known));
            }
        }
    }

    private void validateRoutes(JsonNode node, FieldViolations v) {
        if (node == null || node.isNull()) {
            return;
        }
        if (!node.isObject()) {
            v.add("manifest.routes", MANIFEST_INVALID, "error.theme.manifest.routes");
            return;
        }
        for (Map.Entry<String, JsonNode> e : node.properties()) {
            String path = "manifest.routes." + e.getKey();
            String value = e.getValue().isString() ? e.getValue().stringValue() : null;
            if (!ROUTE_KEYS.contains(e.getKey())) {
                v.add(path, MANIFEST_INVALID, "error.theme.manifest.routeUnknown", e.getKey(), String.join(", ", new TreeSet<>(ROUTE_KEYS)));
            } else if (value == null || !value.startsWith("/") || value.length() > 200) {
                v.add(path, MANIFEST_INVALID, "error.theme.manifest.route");
            } else if (needsSlug(e.getKey()) && !value.contains("{slug}")) {
                v.add(path, MANIFEST_INVALID, "error.theme.manifest.routeSlug");
            } else {
                RouteType.ofKey(e.getKey())
                        .flatMap(type -> RouteTemplates.problem(type, value))
                        .ifPresent(problem -> v.add(path, MANIFEST_INVALID, "error.theme.manifest.routePattern", problem));
            }
        }
    }

    private static boolean needsSlug(String routeKey) {
        return !routeKey.equals("home") && !routeKey.equals("blog");
    }

    private static void optionalText(JsonNode root, String field, int max, FieldViolations v) {
        JsonNode node = root.get(field);
        if (node != null && !node.isNull() && (!node.isString() || node.stringValue().length() > max)) {
            v.add("manifest." + field, MANIFEST_INVALID, "error.theme.manifest.text", max);
        }
    }

    private static void optionalUrl(JsonNode root, String field, String path, FieldViolations v) {
        JsonNode node = root.get(field);
        if (node != null && !node.isNull() && (!node.isString() || !HTTP_URL.matcher(node.stringValue()).matches())) {
            v.add(path, MANIFEST_INVALID, "error.theme.manifest.url");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isString() ? value.stringValue() : null;
    }

    /** Hilfsfunktion für Tests und das Lesen gespeicherter Manifeste. */
    static ThemeManifest read(String json) {
        return JSON.readValue(json, ThemeManifest.class);
    }

    static Optional<JsonNode> parse(byte[] json) {
        try {
            return Optional.ofNullable(JSON.readTree(json));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
