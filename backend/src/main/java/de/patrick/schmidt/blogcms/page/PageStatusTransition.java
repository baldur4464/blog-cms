package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.common.exception.InvalidStatusTransitionException;

import java.util.Map;
import java.util.Set;

/**
 * Erlaubte Statusübergänge für Seiten (ADR-020 Kapitel 3). Rollen werden bereits am
 * Controller geprüft (nur EDITOR/ADMIN), daher keine Rollenlogik wie bei Posts.
 */
public final class PageStatusTransition {

    private static final Map<PageStatus, Set<PageStatus>> TRANSITIONS = Map.of(
            PageStatus.DRAFT, Set.of(PageStatus.PUBLISHED, PageStatus.ARCHIVED),
            PageStatus.PUBLISHED, Set.of(PageStatus.DRAFT, PageStatus.ARCHIVED),
            PageStatus.ARCHIVED, Set.of(PageStatus.DRAFT)
    );

    private PageStatusTransition() {}

    public static void validate(PageStatus current, PageStatus next) {
        if (current == next) {
            throw InvalidStatusTransitionException.of("error.page.sameStatus", current);
        }
        if (!TRANSITIONS.get(current).contains(next)) {
            throw InvalidStatusTransitionException.of("error.status.undefined", current, next);
        }
    }
}
