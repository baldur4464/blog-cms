package de.patrick.schmidt.blogcms.post;

import de.patrick.schmidt.blogcms.common.exception.ForbiddenException;
import de.patrick.schmidt.blogcms.common.exception.InvalidStatusTransitionException;
import de.patrick.schmidt.blogcms.user.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static de.patrick.schmidt.blogcms.post.PostStatus.*;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostStatusTransitionTest {

    @ParameterizedTest
    @CsvSource({
            "DRAFT, REVIEW", "DRAFT, PUBLISHED",
            "REVIEW, PUBLISHED", "REVIEW, DRAFT", "REVIEW, ARCHIVED",
            "PUBLISHED, ARCHIVED", "PUBLISHED, DRAFT",
            "ARCHIVED, DRAFT"
    })
    void editorAndAdminMayPerformAllDefinedTransitions(PostStatus from, PostStatus to) {
        assertThatCode(() -> PostStatusTransition.validate(from, to, Role.EDITOR, false)).doesNotThrowAnyException();
        assertThatCode(() -> PostStatusTransition.validate(from, to, Role.ADMIN, false)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, ARCHIVED", "ARCHIVED, PUBLISHED", "ARCHIVED, REVIEW", "PUBLISHED, REVIEW"})
    void undefinedTransitionIsConflict(PostStatus from, PostStatus to) {
        assertThatThrownBy(() -> PostStatusTransition.validate(from, to, Role.ADMIN, true))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(PostStatus.class)
    void sameStatusIsConflict(PostStatus status) {
        assertThatThrownBy(() -> PostStatusTransition.validate(status, status, Role.ADMIN, true))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, PUBLISHED", "REVIEW, PUBLISHED", "REVIEW, DRAFT", "REVIEW, ARCHIVED",
            "PUBLISHED, ARCHIVED", "PUBLISHED, DRAFT", "ARCHIVED, DRAFT"})
    void authorMayNotPerformEditorialTransitionsEvenOnOwnPost(PostStatus from, PostStatus to) {
        assertThatThrownBy(() -> PostStatusTransition.validate(from, to, Role.AUTHOR, true))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void authorMaySubmitOwnDraftForReviewOnly() {
        assertThatCode(() -> PostStatusTransition.validate(DRAFT, REVIEW, Role.AUTHOR, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> PostStatusTransition.validate(DRAFT, REVIEW, Role.AUTHOR, false))
                .isInstanceOf(ForbiddenException.class);
    }
}
