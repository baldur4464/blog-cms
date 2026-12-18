package de.patrick.schmidt.blogcms.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** JWT-Secret: Länge und kein Platzhalter aus .env.example (ADR-014, ADR-026 Kapitel 8). */
class SecurityPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsPlaceholderFromEnvExample() {
        assertThat(violations("CHANGE_ME_USE_A_LONG_RANDOM_STRING"))
                .anyMatch(v -> v.getMessage().contains("CHANGE_ME"));
        assertThat(violations("prefix-CHANGE_ME-0123456789abcdefghijklmnop")).isNotEmpty();
    }

    @Test
    void rejectsShortSecret() {
        assertThat(violations("too-short")).isNotEmpty();
    }

    @Test
    void acceptsRandomSecret() {
        assertThat(violations("q3H9vLx2Zr8NwPa5Tb7Kc1Md4Fe6Gh0Jk2Lm4Np6Qr8St")).isEmpty();
    }

    private Set<ConstraintViolation<SecurityProperties.Jwt>> violations(String secret) {
        SecurityProperties.Jwt jwt = new SecurityProperties.Jwt();
        jwt.setSecret(secret);
        return validator.validate(jwt);
    }
}
