package de.patrick.schmidt.blogcms.link;

import de.patrick.schmidt.blogcms.category.CategoryTranslation;
import de.patrick.schmidt.blogcms.category.CategoryTranslationRepository;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.page.Page;
import de.patrick.schmidt.blogcms.page.PageRepository;
import de.patrick.schmidt.blogcms.page.PageStatus;
import de.patrick.schmidt.blogcms.site.SiteSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Löst sprachneutrale {@link LinkTarget}s für eine Locale auf (ADR-020 Kapitel 6 und 7).
 * Ein Ziel, das in der Locale nicht erreichbar ist, liefert {@link Optional#empty()}.
 */
@Service
@RequiredArgsConstructor
public class LinkResolver {

    private final PageRepository pageRepository;
    private final CategoryTranslationRepository categoryTranslationRepository;
    private final SiteSettingService siteSettingService;
    private final LocaleService localeService;

    /** Kontext mit Request-lokalem Cache; für einen Menübaum bzw. eine Seite wiederverwenden. */
    public Context forLocale(String locale) {
        return new Context(locale);
    }

    public final class Context {

        private final String locale;
        private final Map<UUID, Optional<Page>> pages = new HashMap<>();
        private final Map<UUID, Optional<CategoryTranslation>> categories = new HashMap<>();
        private Boolean homeAvailable;

        private Context(String locale) {
            this.locale = locale;
        }

        public Optional<ResolvedLink> resolve(LinkTarget target) {
            if (target == null || target.type() == null) {
                return Optional.empty();
            }
            return switch (target.type()) {
                case HOME -> isHomeAvailable() ? Optional.of(ResolvedLink.of(LinkType.HOME)) : Optional.empty();
                case BLOG, NONE -> Optional.of(ResolvedLink.of(target.type()));
                case PAGE -> page(target.pageGroupId())
                        .map(p -> new ResolvedLink(LinkType.PAGE, p.getSlug(), target.anchor(), null));
                case CATEGORY -> category(target.categoryId())
                        .map(c -> new ResolvedLink(LinkType.CATEGORY, c.getSlug(), null, null));
                case URL -> target.url() == null ? Optional.empty()
                        : Optional.of(new ResolvedLink(LinkType.URL, null, null, target.url()));
                case ANCHOR -> target.anchor() == null ? Optional.empty()
                        : Optional.of(new ResolvedLink(LinkType.ANCHOR, null, target.anchor(), null));
            };
        }

        /** Label-Fallback für Menüeinträge ohne eigenes Label: Seitentitel bzw. Kategoriename. */
        public Optional<String> defaultLabel(LinkTarget target) {
            if (target == null || target.type() == null) {
                return Optional.empty();
            }
            return switch (target.type()) {
                case PAGE -> page(target.pageGroupId()).map(Page::getTitle);
                case CATEGORY -> category(target.categoryId()).map(CategoryTranslation::getName);
                case HOME -> siteSettingService.getHomePageGroupId().flatMap(this::page).map(Page::getTitle);
                default -> Optional.empty();
            };
        }

        private boolean isHomeAvailable() {
            if (homeAvailable == null) {
                homeAvailable = siteSettingService.getHomePageGroupId().flatMap(this::page).isPresent();
            }
            return homeAvailable;
        }

        private Optional<Page> page(UUID groupId) {
            if (groupId == null) {
                return Optional.empty();
            }
            return pages.computeIfAbsent(groupId, id ->
                    pageRepository.findByTranslationGroupIdAndLocaleAndStatus(id, locale, PageStatus.PUBLISHED));
        }

        /** Kategorien rendern immer: Fallback auf die Default-Locale (ADR-018 Kapitel 9). */
        private Optional<CategoryTranslation> category(UUID categoryId) {
            if (categoryId == null) {
                return Optional.empty();
            }
            String def = localeService.getDefaultLocale().toLanguageTag();
            return categories.computeIfAbsent(categoryId, id ->
                    categoryTranslationRepository.findByCategory_IdAndLocale(id, locale)
                            .or(() -> categoryTranslationRepository.findByCategory_IdAndLocale(id, def)));
        }
    }
}
