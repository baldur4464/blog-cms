package de.patrick.schmidt.blogcms.theme;

import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.config.SiteProperties;
import de.patrick.schmidt.blogcms.config.ThemeProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

/**
 * Installiert bzw. aktualisiert mitgelieferte Themes beim Start (ADR-023 Kapitel 6).
 * Quelle: {@code app.themes.bundled-location} (Default: {@code classpath*:bundled-themes/*.zip}).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BundledThemeInstaller {

    private final ThemeService themeService;
    private final ThemeProperties themeProperties;
    private final SiteProperties siteProperties;

    @EventListener(ApplicationReadyEvent.class)
    public void installBundledThemes() {
        if (!siteProperties.isThemed()) {
            return;
        }
        Resource[] resources;
        try {
            resources = new PathMatchingResourcePatternResolver().getResources(themeProperties.getBundledLocation());
        } catch (IOException e) {
            log.warn("Could not list bundled themes at {}", themeProperties.getBundledLocation(), e);
            return;
        }
        if (resources.length == 0) {
            log.info("No bundled themes found at {}", themeProperties.getBundledLocation());
        }
        for (Resource resource : resources) {
            try (InputStream in = resource.getInputStream()) {
                themeService.installBundled(in).ifPresent(t ->
                        log.info("Bundled theme installed: id={} version={}", t.getId(), t.getVersion()));
            } catch (ValidationException e) {
                log.error("Bundled theme {} is invalid: {}", resource.getFilename(), e.getViolations());
            } catch (IOException | RuntimeException e) {
                log.error("Could not install bundled theme {}", resource.getFilename(), e);
            }
        }
        if (themeService.effectiveTheme().isEmpty()) {
            log.warn("No usable theme installed – the website shows a placeholder page");
        }
    }
}
