package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.menu.MenuLocationSource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Menüpositionen aus dem Manifest des aktiven Themes (ADR-023 Kapitel 8). Im Modus
 * {@code headless} oder ohne Theme gelten weiter {@code app.menus.locations}.
 */
@Component
@RequiredArgsConstructor
public class ThemeMenuLocations implements MenuLocationSource {

    private final SiteProperties siteProperties;
    private final ThemeService themeService;

    @Override
    public Optional<List<Location>> locations() {
        if (!siteProperties.isThemed()) {
            return Optional.empty();
        }
        return themeService.effectiveTheme()
                .map(themeService::manifest)
                .map(m -> m.menuLocations().stream()
                        .map(l -> new Location(l.key(), l.label() == null ? Map.of() : l.label()))
                        .toList());
    }
}
