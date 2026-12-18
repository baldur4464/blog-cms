package de.patrick.schmidt.blogcms.theme;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimaler SemVer-Vergleich für Theme-Versionen und {@code requires.cms} (ADR-023 Kapitel 4).
 * Ranges: Vergleiche mit {@code >= > <= < =}, {@code ^}, {@code ~}, durch Leerzeichen verknüpft
 * (UND) bzw. {@code ||} (ODER), z. B. {@code ">=2.0.0 <3.0.0 || ^4.1"}.
 */
public record SemVer(int major, int minor, int patch, String preRelease) implements Comparable<SemVer> {

    private static final Pattern FULL = Pattern.compile(
            "^(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?$");
    /** Teilversion in Ranges: {@code 2}, {@code 2.1}, {@code 2.1.3}. */
    private static final Pattern PARTIAL = Pattern.compile(
            "^(0|[1-9]\\d*)(?:\\.(0|[1-9]\\d*))?(?:\\.(0|[1-9]\\d*))?(?:-([0-9A-Za-z.-]+))?$");
    private static final Pattern COMPARATOR = Pattern.compile("^(>=|<=|>|<|=|\\^|~)?\\s*v?(.+)$");

    public static Optional<SemVer> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        Matcher m = FULL.matcher(value.trim());
        if (!m.matches()) {
            return Optional.empty();
        }
        return Optional.of(new SemVer(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                Integer.parseInt(m.group(3)), m.group(4)));
    }

    public static boolean isValid(String value) {
        return parse(value).isPresent();
    }

    @Override
    public int compareTo(SemVer o) {
        int c = Integer.compare(major, o.major);
        if (c == 0) c = Integer.compare(minor, o.minor);
        if (c == 0) c = Integer.compare(patch, o.patch);
        if (c != 0) return c;
        // Vorabversion < Release
        if (preRelease == null) return o.preRelease == null ? 0 : 1;
        if (o.preRelease == null) return -1;
        return preRelease.compareTo(o.preRelease);
    }

    public boolean isGreaterThan(SemVer o) {
        return compareTo(o) > 0;
    }

    /** Ist die Range syntaktisch gültig? */
    public static boolean isValidRange(String range) {
        try {
            new SemVer(0, 0, 0, null).satisfies(range);
            return range != null && !range.isBlank();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** @throws IllegalArgumentException bei ungültiger Range */
    public boolean satisfies(String range) {
        if (range == null || range.isBlank()) {
            throw new IllegalArgumentException("empty range");
        }
        boolean any = false;
        for (String alternative : range.split("\\|\\|", -1)) {
            boolean all = true;
            String trimmed = alternative.trim().replaceAll("(>=|<=|>|<|=|\\^|~)\\s+", "$1");
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("empty alternative");
            }
            for (String comparator : trimmed.split("\\s+")) {
                all &= matches(comparator);
            }
            any |= all;
        }
        return any;
    }

    private boolean matches(String comparator) {
        if (comparator.equals("*") || comparator.equalsIgnoreCase("x")) {
            return true;
        }
        Matcher m = COMPARATOR.matcher(comparator);
        if (!m.matches()) {
            throw new IllegalArgumentException(comparator);
        }
        String op = m.group(1) == null ? "=" : m.group(1);
        Matcher v = PARTIAL.matcher(m.group(2));
        if (!v.matches()) {
            throw new IllegalArgumentException(comparator);
        }
        int major = Integer.parseInt(v.group(1));
        boolean hasMinor = v.group(2) != null;
        boolean hasPatch = v.group(3) != null;
        SemVer base = new SemVer(major, hasMinor ? Integer.parseInt(v.group(2)) : 0,
                hasPatch ? Integer.parseInt(v.group(3)) : 0, v.group(4));
        int c = compareTo(base);
        return switch (op) {
            case ">=" -> c >= 0;
            case ">" -> c > 0;
            case "<=" -> c <= 0;
            case "<" -> c < 0;
            case "^" -> c >= 0 && compareTo(caretUpper(base)) < 0;
            case "~" -> c >= 0 && compareTo(hasMinor
                    ? new SemVer(base.major, base.minor + 1, 0, "0")
                    : new SemVer(base.major + 1, 0, 0, "0")) < 0;
            // "=1.2" bedeutet 1.2.x
            default -> hasPatch ? c == 0 : c >= 0 && compareTo(hasMinor
                    ? new SemVer(base.major, base.minor + 1, 0, "0")
                    : new SemVer(base.major + 1, 0, 0, "0")) < 0;
        };
    }

    /** Obergrenze für ^: erste von 0 verschiedene Stelle wird erhöht. "0" als Pre-Release = kleinste Version. */
    private static SemVer caretUpper(SemVer base) {
        if (base.major > 0) return new SemVer(base.major + 1, 0, 0, "0");
        if (base.minor > 0) return new SemVer(0, base.minor + 1, 0, "0");
        return new SemVer(0, 0, base.patch + 1, "0");
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch + (preRelease == null ? "" : "-" + preRelease);
    }
}
