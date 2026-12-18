package de.patrick.schmidt.blogcms.setup;

import de.patrick.schmidt.blogcms.common.exception.ConflictException;
import de.patrick.schmidt.blogcms.common.exception.ForbiddenException;
import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import de.patrick.schmidt.blogcms.common.exception.TooManyRequestsException;
import de.patrick.schmidt.blogcms.i18n.LocaleService;
import de.patrick.schmidt.blogcms.seo.RouteResolver;
import de.patrick.schmidt.blogcms.setup.dto.SetupRequest;
import de.patrick.schmidt.blogcms.setup.dto.SetupStatusResponse;
import de.patrick.schmidt.blogcms.site.SiteSettingsService;
import de.patrick.schmidt.blogcms.site.dto.UpdateSiteSettingsRequest;
import de.patrick.schmidt.blogcms.user.Role;
import de.patrick.schmidt.blogcms.user.User;
import de.patrick.schmidt.blogcms.user.UserRepository;
import de.patrick.schmidt.blogcms.user.UserStatus;
import de.patrick.schmidt.blogcms.user.event.UserCreatedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

/**
 * Einrichtungsassistent (ADR-026 Kapitel 6): legt den ersten Admin an, solange es noch keinen
 * Benutzer gibt. Benutzer werden nie gelöscht, nur deaktiviert – ist einer angelegt, bleibt der
 * Assistent für immer geschlossen, auch wenn später kein ADMIN mehr existiert.
 */
@Slf4j
@Service
public class SetupService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SiteSettingsService siteSettingsService;
    private final LocaleService localeService;
    private final RouteResolver routes;
    private final SetupProperties properties;
    private final SetupAttemptLimiter limiter;
    private final ApplicationEventPublisher eventPublisher;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;

    /** Gültiger Token; {@code null}, solange keiner erzeugt wurde oder die Einrichtung abgeschlossen ist. */
    private volatile String token;
    /** Merkt sich den Abschluss, damit der Status nicht bei jedem Aufruf die Datenbank fragt. */
    private volatile boolean done;

    public SetupService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                        SiteSettingsService siteSettingsService, LocaleService localeService,
                        RouteResolver routes, SetupProperties properties, SetupAttemptLimiter limiter,
                        ApplicationEventPublisher eventPublisher, JdbcClient jdbc, TransactionTemplate transaction) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.siteSettingsService = siteSettingsService;
        this.localeService = localeService;
        this.routes = routes;
        this.properties = properties;
        this.limiter = limiter;
        this.eventPublisher = eventPublisher;
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    /** Nach Bootstrap (ApplicationRunner): Token festlegen und Hinweis ins Log schreiben. */
    @EventListener(ApplicationReadyEvent.class)
    public void announce() {
        if (!isRequired()) {
            return;
        }
        String configured = properties.getToken();
        if (configured != null && !configured.isBlank()) {
            token = configured.trim();
            log.warn("Setup required: open {} and enter the SETUP_TOKEN from your .env.", setupUrl(null));
            return;
        }
        token = generateToken();
        String banner = "=".repeat(72);
        log.warn("\n{}\n  blog-cms is not set up yet. Open this address to create the first admin:\n\n    {}\n\n"
                        + "  Setup token: {}\n  (new on every start; set SETUP_TOKEN to keep it fixed)\n{}",
                banner, setupUrl(token), token, banner);
    }

    public SetupStatusResponse status() {
        boolean required = isRequired();
        return new SetupStatusResponse(required, required ? routes.publicUrl().orElse(null) : null);
    }

    /**
     * Prüft den Token und legt Admin und Website-Titel in einer Transaktion an.
     *
     * @return der angelegte Admin, damit der Aufrufer ihn anmelden kann
     */
    public User setup(SetupRequest request, String client) {
        if (!isRequired()) {
            throw ResourceNotFoundException.of("error.setup.notAvailable");
        }
        long retryAfter = limiter.retryAfterSeconds(client);
        if (retryAfter > 0) {
            throw TooManyRequestsException.of(retryAfter, "error.setup.tooManyAttempts");
        }
        if (!matches(token, request.token())) {
            limiter.recordFailure(client);
            throw ForbiddenException.of("error.setup.invalidToken");
        }

        User admin = transaction.execute(status -> {
            // Sperre: zwei gleichzeitige Aufrufe ergeben höchstens einen Admin, der zweite erhält 409
            jdbc.sql("LOCK TABLE app_user IN SHARE ROW EXCLUSIVE MODE").update();
            if (userRepository.count() > 0) {
                throw ConflictException.of("error.setup.alreadyDone");
            }
            User user = userRepository.save(User.builder()
                    .username(request.username())
                    .email(request.email())
                    .password(passwordEncoder.encode(request.password()))
                    .role(Role.ADMIN)
                    .status(UserStatus.ACTIVE)
                    .preferredLocale(adminLocale(request.adminLocale()))
                    .mustChangePassword(false)   // selbst gewählt, kein erzwungener Wechsel
                    .build());
            saveSite(request);
            eventPublisher.publishEvent(new UserCreatedEvent(user));
            return user;
        });

        done = true;
        token = null;
        log.info("Setup: admin '{}' created, setup is closed.", admin.getUsername());
        return admin;
    }

    boolean isRequired() {
        if (done) {
            return false;
        }
        if (userRepository.count() > 0) {
            done = true;
            token = null;
            return false;
        }
        return true;
    }

    private void saveSite(SetupRequest request) {
        String locale = localeService.getDefaultLocale().toLanguageTag();
        String tagline = request.tagline() == null ? "" : request.tagline();
        siteSettingsService.update(new UpdateSiteSettingsRequest(
                Map.of(locale, request.siteTitle()),
                Map.of(locale, tagline),
                null));
    }

    private String adminLocale(String tag) {
        if (tag == null || tag.isBlank()) {
            return null;
        }
        return localeService.match(tag).map(Locale::toLanguageTag).orElse(null);
    }

    private String setupUrl(String token) {
        String base = routes.publicUrl().orElse("http://<server>");
        return base + "/admin/setup" + (token != null ? "?token=" + token : "");
    }

    /** Vergleich in konstanter Zeit, unabhängig von der Länge (Hashes gleicher Länge). */
    static boolean matches(String expected, String given) {
        if (expected == null || given == null) {
            return false;
        }
        return MessageDigest.isEqual(sha256(expected), sha256(given.trim()));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String generateToken() {
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
