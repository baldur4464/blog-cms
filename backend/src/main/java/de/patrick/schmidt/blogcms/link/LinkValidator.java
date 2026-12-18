package de.patrick.schmidt.blogcms.link;

import de.patrick.schmidt.blogcms.common.FieldViolations;

import java.util.Set;
import java.util.regex.Pattern;

/** Strukturelle Prüfung eines {@link LinkTarget} (ADR-020 Kapitel 6). Existenz prüft {@link ContentReferenceChecker}. */
public final class LinkValidator {

    /** Sprungmarke: Kleinbuchstaben, Ziffern, einzelne Bindestriche. */
    public static final Pattern ANCHOR = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    public static final int ANCHOR_MAX_LENGTH = 100;

    private static final Pattern URL = Pattern.compile("^(https?://[^\\s]+|mailto:[^\\s]+|tel:[+0-9()\\s-]+)$",
            Pattern.CASE_INSENSITIVE);
    private static final int URL_MAX_LENGTH = 2000;

    private LinkValidator() {}

    /**
     * @param path     Feldpfad des Link-Objekts, z. B. {@code items[0].target}
     * @param allowed  für diesen Kontext erlaubte Typen
     */
    public static void validate(LinkTarget link, String path, Set<LinkType> allowed,
                                FieldViolations violations, ContentReferences refs) {
        if (link == null) {
            violations.add(path, FieldViolations.NOT_NULL, "error.field.required");
            return;
        }
        if (link.type() == null) {
            violations.add(path + ".type", FieldViolations.NOT_NULL, "error.field.required");
            return;
        }
        if (!allowed.contains(link.type())) {
            violations.add(path + ".type", FieldViolations.ENUM_INVALID, "error.field.enumInvalid", allowed.toString());
            return;
        }
        switch (link.type()) {
            case PAGE -> {
                if (link.pageGroupId() == null) {
                    violations.add(path + ".pageGroupId", FieldViolations.NOT_NULL, "error.field.required");
                } else {
                    refs.pageGroup(path + ".pageGroupId", link.pageGroupId());
                }
                if (link.anchor() != null && !link.anchor().isBlank()) {
                    validateAnchor(link.anchor(), path + ".anchor", violations);
                }
            }
            case CATEGORY -> {
                if (link.categoryId() == null) {
                    violations.add(path + ".categoryId", FieldViolations.NOT_NULL, "error.field.required");
                } else {
                    refs.category(path + ".categoryId", link.categoryId());
                }
            }
            case URL -> {
                String url = link.url() == null ? "" : link.url().trim();
                if (url.isEmpty()) {
                    violations.add(path + ".url", FieldViolations.NOT_BLANK, "error.field.required");
                } else if (url.length() > URL_MAX_LENGTH) {
                    violations.add(path + ".url", FieldViolations.SIZE, "error.field.size", 1, URL_MAX_LENGTH);
                } else if (!URL.matcher(url).matches()) {
                    violations.add(path + ".url", FieldViolations.PATTERN, "error.field.url");
                }
            }
            case ANCHOR -> {
                if (link.anchor() == null || link.anchor().isBlank()) {
                    violations.add(path + ".anchor", FieldViolations.NOT_BLANK, "error.field.required");
                } else {
                    validateAnchor(link.anchor(), path + ".anchor", violations);
                }
            }
            case HOME, BLOG, NONE -> { /* keine weiteren Felder */ }
        }
    }

    public static boolean validateAnchor(String anchor, String path, FieldViolations violations) {
        if (anchor.length() > ANCHOR_MAX_LENGTH) {
            violations.add(path, FieldViolations.SIZE, "error.field.size", 1, ANCHOR_MAX_LENGTH);
            return false;
        }
        if (!ANCHOR.matcher(anchor).matches()) {
            violations.add(path, FieldViolations.PATTERN, "error.field.anchor");
            return false;
        }
        return true;
    }
}
