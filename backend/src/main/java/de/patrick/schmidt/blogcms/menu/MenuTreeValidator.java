package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.config.MenuProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import de.patrick.schmidt.blogcms.link.LinkTarget;
import de.patrick.schmidt.blogcms.link.LinkType;
import de.patrick.schmidt.blogcms.link.LinkValidator;
import de.patrick.schmidt.blogcms.menu.dto.MenuItemDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Strukturelle Validierung eines Menübaums (ADR-020 Kapitel 8): Tiefe, Anzahl, Link-Ziele
 * und Labels. Liefert den normalisierten Baum (Labels auf Supported-Locale-Tags, leere
 * Labels entfernt, Link-Felder passend zum Typ).
 */
@Component
@RequiredArgsConstructor
public class MenuTreeValidator {

    static final int LABEL_MAX_LENGTH = 100;

    private final MenuProperties menuProperties;
    private final LocaleService localeService;

    public List<MenuItemDto> validate(List<MenuItemDto> items, FieldViolations violations, ContentReferences refs) {
        if (items == null) {
            return List.of();
        }
        int total = count(items);
        if (total > menuProperties.getMaxItems()) {
            violations.add("items", FieldViolations.SIZE, "error.field.size", 0, menuProperties.getMaxItems());
            return items;
        }
        return level(items, "items", 1, violations, refs, new HashSet<>());
    }

    private List<MenuItemDto> level(List<MenuItemDto> items, String path, int depth,
                                    FieldViolations v, ContentReferences refs, Set<UUID> seenIds) {
        List<MenuItemDto> result = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            String itemPath = path + "[" + i + "]";
            MenuItemDto item = items.get(i);
            if (item == null) {
                v.add(itemPath, FieldViolations.NOT_NULL, "error.field.required");
                continue;
            }
            if (item.id() != null && !seenIds.add(item.id())) {
                v.add(itemPath + ".id", FieldViolations.DUPLICATE, "error.field.duplicate", item.id());
            }

            LinkValidator.validate(item.target(), itemPath + ".target", LinkType.MENU_TYPES, v, refs);
            LinkTarget target = item.target() != null ? item.target().normalized() : null;

            Map<String, String> labels = labels(item.labels(), itemPath + ".labels", v);
            if (target != null && (target.type() == LinkType.URL || target.type() == LinkType.NONE)) {
                String def = localeService.getDefaultLocale().toLanguageTag();
                if (!labels.containsKey(def)) {
                    v.add(itemPath + ".labels." + def, FieldViolations.NOT_BLANK, "error.menu.defaultLabelRequired", def);
                }
            }

            List<MenuItemDto> children = item.children() == null ? List.of() : item.children();
            if (!children.isEmpty() && depth >= menuProperties.getMaxDepth()) {
                v.add(itemPath + ".children", FieldViolations.MAX_DEPTH, "error.menu.maxDepth", menuProperties.getMaxDepth());
                children = List.of();
            }
            List<MenuItemDto> validChildren = level(children, itemPath + ".children", depth + 1, v, refs, seenIds);

            result.add(new MenuItemDto(item.id(), labels, target, item.opensInNewTab(), validChildren));
        }
        return result;
    }

    /** Labels nur in Supported-Locales; leere Labels werden verworfen. */
    private Map<String, String> labels(Map<String, String> raw, String path, FieldViolations v) {
        Map<String, String> result = new LinkedHashMap<>();
        if (raw == null) {
            return result;
        }
        raw.forEach((localeTag, label) -> {
            Optional<Locale> locale = localeService.match(localeTag);
            if (locale.isEmpty()) {
                v.add(path + "." + localeTag, FieldViolations.ENUM_INVALID, "error.locale.unsupported", localeTag);
                return;
            }
            if (label == null || label.isBlank()) {
                return;
            }
            String trimmed = label.trim();
            if (trimmed.length() > LABEL_MAX_LENGTH) {
                v.add(path + "." + localeTag, FieldViolations.SIZE, "error.field.size", 1, LABEL_MAX_LENGTH);
                return;
            }
            result.put(locale.get().toLanguageTag(), trimmed);
        });
        return result;
    }

    private static int count(List<MenuItemDto> items) {
        int n = 0;
        for (MenuItemDto item : items) {
            if (item != null) {
                n += 1 + (item.children() == null ? 0 : count(item.children()));
            }
        }
        return n;
    }
}
