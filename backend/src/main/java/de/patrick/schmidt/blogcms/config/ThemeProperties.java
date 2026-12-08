package de.patrick.schmidt.blogcms.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Theme-Pakete, Auslieferung und Sicherheit (ADR-023 Kapitel 5, 7 und 10). */
@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.themes")
public class ThemeProperties {

    /** Maximale Größe des hochgeladenen ZIPs. Muss ≤ spring.servlet.multipart.max-file-size sein. */
    @NotNull
    private DataSize maxUploadSize = DataSize.ofMegabytes(20);

    /** Maximale Summe der entpackten Dateien (Schutz vor ZIP-Bomben). */
    @NotNull
    private DataSize maxUnpackedSize = DataSize.ofMegabytes(100);

    @Min(1)
    private int maxFiles = 2000;

    /**
     * Mitgelieferte Themes (ADR-023 Kapitel 6): Ressourcen-Muster für ZIPs, die beim Start
     * installiert bzw. aktualisiert werden.
     */
    private String bundledLocation = "classpath*:bundled-themes/*.zip";

    /** Theme, das ausgeliefert wird, wenn keins aktiv oder das aktive defekt ist. */
    private String fallbackTheme = "default";

    /**
     * Zusätzliche Quellen je CSP-Direktive, z. B. {@code style-src: [https://fonts.googleapis.com]}.
     * Grundlage ist eine strikte Policy mit {@code 'self'} (ADR-023 Kapitel 10).
     */
    @NotNull
    private Map<String, List<String>> csp = new LinkedHashMap<>();
}
