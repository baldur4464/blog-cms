package de.patrick.schmidt.blogcms.system;

import de.patrick.schmidt.blogcms.BackendApplication;
import de.patrick.schmidt.blogcms.theme.SemVer;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Version des CMS aus dem Manifest des gebauten JARs. Beim Start aus der IDE bzw. mit
 * {@code spring-boot:run} ist sie unbekannt – {@code requires.cms} wird dann nicht geprüft.
 */
@Component
public class CmsVersion {

    private final String version;

    public CmsVersion() {
        this(BackendApplication.class.getPackage().getImplementationVersion());
    }

    public CmsVersion(String version) {
        this.version = version;
    }

    /** z. B. {@code 2.0.0}, sonst {@code "dev"}. */
    public String display() {
        return version != null ? version : "dev";
    }

    /** {@code -SNAPSHOT} zählt als Vorabversion. */
    public Optional<SemVer> semVer() {
        return SemVer.parse(version);
    }

    /**
     * Nur für Release-Builds ({@code X.Y.Z}): {@code dev}, Vorabversionen und edge-Builds
     * ({@code 0.0.0+edge.<sha>}) sind leer.
     */
    public Optional<SemVer> release() {
        return version != null && !version.contains("+")
                ? semVer().filter(v -> v.preRelease() == null)
                : Optional.empty();
    }
}
