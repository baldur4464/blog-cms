package de.patrick.schmidt.blogcms.page.section;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SectionResolverTest {

    @Test
    void resolvedFieldNames() {
        assertThat(SectionResolver.resolvedName("imageMediaId")).isEqualTo("image");
        assertThat(SectionResolver.resolvedName("imageMediaIds")).isEqualTo("images");
        assertThat(SectionResolver.resolvedName("categoryId")).isEqualTo("category");
    }
}
