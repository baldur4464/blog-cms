package de.patrick.schmidt.blogcms.system;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import de.patrick.schmidt.blogcms.config.UpdateCheckProperties;
import de.patrick.schmidt.blogcms.theme.SemVer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Hinweis auf neue Versionen (ADR-025 Kapitel 8): fragt regelmäßig das neueste Release bei der
 * GitHub-API ab. Gesendet wird nur die Anfrage selbst (User-Agent {@code blog-cms}, keine Version,
 * keine Daten über die Installation). Nur Release-Builds fragen; Fehler bleiben folgenlos.
 */
@Slf4j
@Service
public class UpdateCheckService {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final String RELEASE_PAGE_PREFIX = "https://github.com/";

    /** Neuere Version als die installierte, mit Link auf die Release-Notes. */
    public record AvailableUpdate(String version, String url) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GitHubRelease(@JsonProperty("tag_name") String tagName,
                         @JsonProperty("html_url") String htmlUrl,
                         boolean draft,
                         boolean prerelease) {}

    private final UpdateCheckProperties properties;
    private final CmsVersion cmsVersion;
    private final RestClient client;
    private final AtomicReference<AvailableUpdate> available = new AtomicReference<>();
    private volatile boolean failureLogged;

    @Autowired
    public UpdateCheckService(UpdateCheckProperties properties, CmsVersion cmsVersion) {
        this(properties, cmsVersion, RestClient.builder().requestFactory(requestFactory()));
    }

    UpdateCheckService(UpdateCheckProperties properties, CmsVersion cmsVersion, RestClient.Builder builder) {
        this.properties = properties;
        this.cmsVersion = cmsVersion;
        this.client = builder
                .defaultHeader(HttpHeaders.USER_AGENT, "blog-cms")
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    /** Neuere Version, sofern bekannt; leer bei aktueller Version, abgeschalteter Prüfung oder Fehlern. */
    public Optional<AvailableUpdate> availableUpdate() {
        return properties.isEnabled() ? Optional.ofNullable(available.get()) : Optional.empty();
    }

    /** Erste Abfrage kurz nach dem Start, danach im Abstand {@code app.update-check.interval}. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${app.update-check.interval:PT24H}")
    public void check() {
        if (!properties.isEnabled()) {
            return;
        }
        Optional<SemVer> current = cmsVersion.release();
        if (current.isEmpty()) {
            return;   // dev, edge, Vorabversion: kein sinnvoller Vergleich
        }
        GitHubRelease release;
        try {
            release = client.get().uri(properties.getUrl()).retrieve().body(GitHubRelease.class);
        } catch (RestClientException e) {
            if (!failureLogged) {
                log.info("Update check failed, will retry later: {}", e.getMessage());
                failureLogged = true;
            }
            return;   // letzten bekannten Stand behalten
        }
        failureLogged = false;
        available.set(evaluate(release, current.get()).orElse(null));
    }

    static Optional<AvailableUpdate> evaluate(GitHubRelease release, SemVer current) {
        if (release == null || release.draft() || release.prerelease() || release.tagName() == null
                || release.htmlUrl() == null || !release.htmlUrl().startsWith(RELEASE_PAGE_PREFIX)) {
            return Optional.empty();
        }
        String tag = release.tagName().startsWith("v") ? release.tagName().substring(1) : release.tagName();
        return SemVer.parse(tag)
                .filter(v -> v.preRelease() == null && v.isGreaterThan(current))
                .map(v -> new AvailableUpdate(tag, release.htmlUrl()));
    }
}
