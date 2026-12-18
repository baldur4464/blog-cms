package de.patrick.schmidt.blogcms.setup;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Einrichtungsassistent (ADR-026 Kapitel 6). */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.setup")
public class SetupProperties {

    /**
     * Token für den Assistenten ({@code SETUP_TOKEN}). Leer = das Backend erzeugt beim Start einen
     * zufälligen Token und schreibt ihn ins Log.
     */
    private String token;
}
