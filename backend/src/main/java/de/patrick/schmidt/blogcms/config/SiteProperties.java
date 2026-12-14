package de.patrick.schmidt.blogcms.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Betriebsart der Installation (ADR-023 Kapitel 3). */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.site")
public class SiteProperties {

    public enum Mode {
        /** Das CMS hostet die Website: aktives Theme unter {@code /}. */
        THEMED,
        /** Nur API und Admin; die Website ist ein separates Frontend. */
        HEADLESS
    }

    private Mode mode = Mode.THEMED;

    public boolean isThemed() {
        return mode == Mode.THEMED;
    }
}
