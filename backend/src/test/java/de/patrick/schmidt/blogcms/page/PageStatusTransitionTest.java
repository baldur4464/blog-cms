package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.common.exception.InvalidStatusTransitionException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageStatusTransitionTest {

    @ParameterizedTest
    @CsvSource({"DRAFT, PUBLISHED", "DRAFT, ARCHIVED", "PUBLISHED, DRAFT", "PUBLISHED, ARCHIVED", "ARCHIVED, DRAFT"})
    void definedTransitionsAreAllowed(PageStatus from, PageStatus to) {
        assertThatCode(() -> PageStatusTransition.validate(from, to)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"ARCHIVED, PUBLISHED"})
    void undefinedTransitionIsConflict(PageStatus from, PageStatus to) {
        assertThatThrownBy(() -> PageStatusTransition.validate(from, to))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(PageStatus.class)
    void sameStatusIsConflict(PageStatus status) {
        assertThatThrownBy(() -> PageStatusTransition.validate(status, status))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }
}
