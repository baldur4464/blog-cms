package de.patrick.schmidt.blogcms.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    @Valid
    private Jwt jwt = new Jwt();
    private Cookie cookie = new Cookie();
    private Cors cors = new Cors();

    @Getter
    @Setter
    public static class Jwt {
        @NotBlank
        @Size(min = 32, message = "JWT secret must be at least 32 characters (256 bits)")
        // Platzhalter aus .env.example verweigern (ADR-026 Kapitel 8): sonst kennt jeder das Secret
        @Pattern(regexp = "(?s)(?!.*CHANGE_ME).*",
                message = "JWT secret still contains the placeholder CHANGE_ME from .env.example; "
                        + "set a random value, e.g. openssl rand -base64 48")
        private String secret;
        private Duration accessTokenTtl = Duration.ofMinutes(15);
        private Duration refreshTokenTtl = Duration.ofDays(14);
    }

    @Getter
    @Setter
    public static class Cookie {
        private boolean secure = true;
        private String sameSite = "Strict";
        /**
         * Domain des Refresh-Cookies. Leer (Default) = nur der Host, der das Cookie gesetzt hat –
         * empfohlen, damit Themes auf einer anderen Domain es nie erhalten (ADR-023 Kapitel 10).
         */
        private String domain;
    }

    /**
     * Origins, die die API mit Credentials aufrufen dürfen (ADR-023 Kapitel 9). Nur nötig, wenn
     * der Admin die API über eine andere Origin anspricht ({@code VITE_API_URL}); leer = kein CORS.
     */
    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }
}
