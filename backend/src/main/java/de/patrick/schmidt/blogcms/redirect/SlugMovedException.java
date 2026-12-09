package de.patrick.schmidt.blogcms.redirect;

import de.patrick.schmidt.blogcms.common.exception.ResourceNotFoundException;
import lombok.Getter;

/**
 * Der Slug gehört nicht mehr zu diesem Inhalt; {@link #getSlug()} ist der aktuelle.
 * Die Public API antwortet {@code 404} mit {@code code: MOVED} und {@code slug} (ADR-024 Kapitel 8).
 */
@Getter
public class SlugMovedException extends ResourceNotFoundException {

    private final String slug;

    public SlugMovedException(String slug) {
        super("Moved to slug '" + slug + "'");
        this.slug = slug;
    }
}
