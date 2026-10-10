package de.patrick.schmidt.blogcms.common;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    @ParameterizedTest
    @CsvSource({
            "NotBlank, NOT_BLANK",
            "NotNull, NOT_NULL",
            "Size, SIZE",
            "Pattern, PATTERN",
            "Email, EMAIL",
            "Positive, POSITIVE"
    })
    void mapsBeanValidationCodesToCatalogCodes(String constraint, String expected) {
        assertThat(GlobalExceptionHandler.toFieldCode(constraint)).isEqualTo(expected);
    }
}
