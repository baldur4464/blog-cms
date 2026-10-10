package de.patrick.schmidt.blogcms.post;

import de.patrick.schmidt.blogcms.common.exception.ForbiddenException;
import de.patrick.schmidt.blogcms.common.exception.InvalidStatusTransitionException;
import de.patrick.schmidt.blogcms.user.Role;

import java.util.Map;
import java.util.Set;

/**
 * Encodes the allowed status transitions and role-based permissions per ADR-013 (incl. Patch).
 * <ul>
 *   <li>transition not defined → 409 STATUS_TRANSITION_INVALID</li>
 *   <li>transition defined, but role not allowed or AUTHOR acts on a foreign post → 403 FORBIDDEN</li>
 * </ul>
 */
public final class PostStatusTransition {

    private static final Map<PostStatus, Set<PostStatus>> TRANSITIONS = Map.of(
            PostStatus.DRAFT, Set.of(PostStatus.REVIEW, PostStatus.PUBLISHED),
            PostStatus.REVIEW, Set.of(PostStatus.PUBLISHED, PostStatus.DRAFT, PostStatus.ARCHIVED),
            PostStatus.PUBLISHED, Set.of(PostStatus.ARCHIVED, PostStatus.DRAFT),
            PostStatus.ARCHIVED, Set.of(PostStatus.DRAFT)
    );

    private PostStatusTransition() {}

    public static void validate(PostStatus current, PostStatus next, Role actorRole, boolean isOwner) {
        if (current == next) {
            throw InvalidStatusTransitionException.of("error.status.sameStatus", current);
        }
        if (!TRANSITIONS.get(current).contains(next)) {
            throw InvalidStatusTransitionException.of("error.status.undefined", current, next);
        }

        if (actorRole == Role.AUTHOR) {
            // AUTHOR may only submit for review (DRAFT → REVIEW), and only own posts
            if (current != PostStatus.DRAFT || next != PostStatus.REVIEW) {
                throw ForbiddenException.of("error.status.notAllowed", current, next, actorRole);
            }
            if (!isOwner) {
                throw ForbiddenException.of("error.status.authorOwnership");
            }
        }
    }
}
