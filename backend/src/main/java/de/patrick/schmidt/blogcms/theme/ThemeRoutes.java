package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.seo.RouteSource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Routen-Muster aus dem Manifest des aktiven Themes (ADR-024 Kapitel 3). Fehlt {@code routes}
 * im Manifest, gilt das Default-Schema. Im Modus {@code headless} oder ohne Theme gilt
 * {@code app.site.routes}.
 */
@Component
@RequiredArgsConstructor
public class ThemeRoutes implements RouteSource {

    private final SiteProperties siteProperties;
    private final ThemeService themeService;

    @Override
    public Optional<Map<String, String>> routes() {
        if (!siteProperties.isThemed()) {
            return Optional.empty();
        }
        return themeService.effectiveTheme()
                .map(themeService::manifest)
                .map(m -> m.routes() == null ? Map.of() : m.routes());
    }
}
