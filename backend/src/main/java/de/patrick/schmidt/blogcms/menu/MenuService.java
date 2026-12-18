package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.common.FieldViolations;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.config.MenuProperties;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.link.ContentReferenceChecker;
import de.patrick.schmidt.blogcms.link.ContentReferences;
import de.patrick.schmidt.blogcms.link.LinkResolver;
import de.patrick.schmidt.blogcms.link.LinkType;
import de.patrick.schmidt.blogcms.link.ResolvedLink;
import de.patrick.schmidt.blogcms.menu.dto.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Menüs je Position (ADR-020 Kapitel 6–8). */
@Service
@RequiredArgsConstructor
public class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final MenuTreeValidator treeValidator;
    private final ContentReferenceChecker referenceChecker;
    private final LinkResolver linkResolver;
    private final MenuProperties menuProperties;
    private final LocaleService localeService;
    private final EntityManager entityManager;
    private final ObjectProvider<MenuLocationSource> locationSources;

    // ── Public API ──────────────────────────────────────────────────────────

    /** Nur Einträge, deren Ziel in der Locale erreichbar ist (ADR-020 Kapitel 6 „Sichtbarkeit"). */
    @Transactional(readOnly = true)
    public PublicMenuResponse findPublic(String location, String locale) {
        requireOffered(location);
        Map<UUID, List<MenuItem>> byParent = childrenByParent(menuItemRepository.findByLocationOrderByPositionAsc(location));
        LinkResolver.Context links = linkResolver.forLocale(locale);
        String def = localeService.getDefaultLocale().toLanguageTag();
        return new PublicMenuResponse(location, publicLevel(byParent, null, links, locale, def));
    }

    private List<PublicMenuResponse.Item> publicLevel(Map<UUID, List<MenuItem>> byParent, UUID parentId,
                                                       LinkResolver.Context links, String locale, String def) {
        List<PublicMenuResponse.Item> result = new ArrayList<>();
        for (MenuItem item : byParent.getOrDefault(parentId, List.of())) {
            Optional<ResolvedLink> target = links.resolve(item.target());
            if (target.isEmpty()) {
                continue;   // Ziel in dieser Sprache nicht erreichbar → samt Unterpunkten ausblenden
            }
            List<PublicMenuResponse.Item> children = publicLevel(byParent, item.getId(), links, locale, def);
            if (item.getTargetType() == LinkType.NONE && children.isEmpty()) {
                continue;   // reine Überschrift ohne sichtbare Unterpunkte
            }
            Optional<String> label = label(item, locale)
                    .or(() -> links.defaultLabel(item.target()))
                    .or(() -> label(item, def));
            if (label.isEmpty()) {
                continue;
            }
            result.add(new PublicMenuResponse.Item(item.getId(), label.get(), target.get(), item.isOpenInNewTab(), children));
        }
        return result;
    }

    // ── Admin API ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public MenuConfigResponse config() {
        List<MenuLocationSource.Location> offered = offeredLocations();
        List<String> keys = offered.stream().map(MenuLocationSource.Location::key).toList();
        Map<String, Map<String, String>> labels = new LinkedHashMap<>();
        offered.forEach(l -> labels.put(l.key(), l.label()));
        // ADR-023 Kapitel 8: gepflegte Menüs, die das aktive Theme nicht anbietet, bleiben erhalten
        List<String> unused = menuItemRepository.findDistinctLocations().stream()
                .filter(l -> !keys.contains(l))
                .sorted()
                .toList();
        return new MenuConfigResponse(keys, menuProperties.getMaxDepth(), menuProperties.getMaxItems(), labels, unused);
    }

    @Transactional(readOnly = true)
    public MenuDto findForAdmin(String location) {
        requireEditable(location);
        Map<UUID, List<MenuItem>> byParent = childrenByParent(menuItemRepository.findByLocationOrderByPositionAsc(location));
        return new MenuDto(location, adminLevel(byParent, null));
    }

    /** Ersetzt den kompletten Baum einer Position transaktional (ADR-020 Kapitel 8). */
    @Transactional
    public MenuDto replace(String location, List<MenuItemDto> items) {
        requireEditable(location);

        FieldViolations violations = new FieldViolations();
        ContentReferences refs = new ContentReferences();
        List<MenuItemDto> tree = treeValidator.validate(items, violations, refs);
        referenceChecker.check(refs, violations);
        violations.throwIfAny();

        // IDs nur übernehmen, wenn sie bereits zu dieser Position gehören (sonst PK-Konflikt mit anderen Menüs)
        Set<UUID> ownIds = menuItemRepository.findByLocationOrderByPositionAsc(location).stream()
                .map(MenuItem::getId).collect(Collectors.toSet());
        menuItemRepository.deleteAllByLocation(location);
        persistLevel(location, tree, null, ownIds);
        entityManager.flush();
        entityManager.clear();

        return findForAdmin(location);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void persistLevel(String location, List<MenuItemDto> items, UUID parentId, Set<UUID> ownIds) {
        for (int i = 0; i < items.size(); i++) {
            MenuItemDto dto = items.get(i);
            MenuItem item = MenuItem.builder()
                    .location(location)
                    .parentId(parentId)
                    .position(i)
                    .openInNewTab(dto.opensInNewTab())
                    .build();
            item.setId(dto.id() != null && ownIds.contains(dto.id()) ? dto.id() : UUID.randomUUID());
            item.applyTarget(dto.target());
            dto.labels().forEach((locale, label) -> item.getTranslations().add(
                    MenuItemTranslation.builder().menuItem(item).locale(locale).label(label).build()));
            // persist statt save: IDs sind vorab vergeben, Eltern werden vor Kindern eingefügt
            entityManager.persist(item);
            persistLevel(location, dto.children(), item.getId(), ownIds);
        }
    }

    private List<MenuItemDto> adminLevel(Map<UUID, List<MenuItem>> byParent, UUID parentId) {
        return byParent.getOrDefault(parentId, List.of()).stream()
                .map(item -> new MenuItemDto(
                        item.getId(),
                        item.getTranslations().stream()
                                .sorted(Comparator.comparing(MenuItemTranslation::getLocale))
                                .collect(Collectors.toMap(MenuItemTranslation::getLocale, MenuItemTranslation::getLabel,
                                        (a, b) -> a, LinkedHashMap::new)),
                        item.target(),
                        item.isOpenInNewTab(),
                        adminLevel(byParent, item.getId())))
                .toList();
    }

    private static Map<UUID, List<MenuItem>> childrenByParent(List<MenuItem> items) {
        Map<UUID, List<MenuItem>> byParent = new HashMap<>();
        for (MenuItem item : items) {   // bereits nach position sortiert
            byParent.computeIfAbsent(item.getParentId(), k -> new ArrayList<>()).add(item);
        }
        return byParent;
    }

    private static Optional<String> label(MenuItem item, String locale) {
        return item.getTranslations().stream()
                .filter(t -> t.getLocale().equals(locale))
                .map(MenuItemTranslation::getLabel)
                .findFirst();
    }

    /**
     * Angebotene Positionen: aus dem aktiven Theme (Modus {@code themed}, ADR-023), sonst
     * {@code app.menus.locations} (ADR-020 Kapitel 6).
     */
    private List<MenuLocationSource.Location> offeredLocations() {
        return locationSources.orderedStream()
                .map(MenuLocationSource::locations)
                .flatMap(Optional::stream)
                .findFirst()
                .orElseGet(() -> menuProperties.getLocations().stream()
                        .map(l -> new MenuLocationSource.Location(l, Map.of()))
                        .toList());
    }

    private boolean isOffered(String location) {
        return offeredLocations().stream().anyMatch(l -> l.key().equals(location));
    }

    /** Public API: nur Positionen, die das aktive Theme kennt. */
    private void requireOffered(String location) {
        if (!isOffered(location)) {
            throw ResourceNotFoundException.of("error.menu.locationUnknown", location);
        }
    }

    /** Admin: zusätzlich gepflegte, aktuell nicht verwendete Positionen (zum Ansehen und Aufräumen). */
    private void requireEditable(String location) {
        if (!isOffered(location) && !menuItemRepository.existsByLocation(location)) {
            throw ResourceNotFoundException.of("error.menu.locationUnknown", location);
        }
    }
}
