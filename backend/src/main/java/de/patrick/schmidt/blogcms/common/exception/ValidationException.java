package de.patrick.schmidt.blogcms.common.exception;

import java.util.List;

/**
 * Fachliche Validierung mit Feldpfaden, die Bean Validation nicht abbilden kann
 * (z. B. typ-abhängige Sektionen, ADR-020). Wird als 400 VALIDATION_FAILED gemappt (ADR-015).
 */
public class ValidationException extends RuntimeException {

    /** Ein Feldfehler: Pfad, Fehlercode (ADR-015 Kapitel 6) und lokalisierbarer Message-Key. */
    public record Violation(String field, String code, String messageKey, Object[] args) {}

    private final transient List<Violation> violations;

    public ValidationException(List<Violation> violations) {
        super("Validation failed for " + violations.size() + " field(s)");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> getViolations() {
        return violations;
    }
}
