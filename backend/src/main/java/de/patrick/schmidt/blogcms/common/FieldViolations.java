package de.patrick.schmidt.blogcms.common;

import de.patrick.schmidt.blogcms.common.exception.ValidationException;

import java.util.ArrayList;
import java.util.List;

/**
 * Sammelt Feldfehler über eine ganze Anfrage, damit der Client alle Fehler auf einmal
 * erhält (ADR-015). Codes ergänzen den Katalog aus ADR-015 Kapitel 6 (siehe ADR-020).
 */
public class FieldViolations {

    public static final String NOT_BLANK = "NOT_BLANK";
    public static final String NOT_NULL = "NOT_NULL";
    public static final String SIZE = "SIZE";
    public static final String PATTERN = "PATTERN";
    public static final String ENUM_INVALID = "ENUM_INVALID";
    public static final String TYPE_MISMATCH = "TYPE_MISMATCH";
    public static final String UNKNOWN_FIELD = "UNKNOWN_FIELD";
    public static final String DUPLICATE = "DUPLICATE";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String RESERVED = "RESERVED";
    public static final String MAX_DEPTH = "MAX_DEPTH";

    private final List<ValidationException.Violation> violations = new ArrayList<>();

    public void add(String field, String code, String messageKey, Object... args) {
        violations.add(new ValidationException.Violation(field, code, messageKey, args));
    }

    public boolean isEmpty() {
        return violations.isEmpty();
    }

    public List<ValidationException.Violation> list() {
        return List.copyOf(violations);
    }

    /** Wirft eine {@link ValidationException}, falls Fehler gesammelt wurden. */
    public void throwIfAny() {
        if (!violations.isEmpty()) {
            throw new ValidationException(violations);
        }
    }
}
