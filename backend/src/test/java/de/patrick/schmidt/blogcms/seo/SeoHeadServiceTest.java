package de.patrick.schmidt.blogcms.seo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SeoHeadServiceTest {

    @Test
    void readsPageNumberFromQuery() {
        assertThat(SeoHeadService.pageParam("/de/blog")).isEqualTo(1);
        assertThat(SeoHeadService.pageParam("/de/blog?page=3")).isEqualTo(3);
        assertThat(SeoHeadService.pageParam("/de/blog?utm=x&page=2#top")).isEqualTo(2);
        assertThat(SeoHeadService.pageParam("/de/blog?subpage=4")).isEqualTo(1);
        assertThat(SeoHeadService.pageParam("/de/blog?page=0")).isEqualTo(1);
        assertThat(SeoHeadService.pageParam("/de/blog?page=abc")).isEqualTo(1);
    }

    @Test
    void formatsOpenGraphLocale() {
        assertThat(SeoHeadService.ogLocale("de")).isEqualTo("de");
        assertThat(SeoHeadService.ogLocale("de-AT")).isEqualTo("de_AT");
        assertThat(SeoHeadService.ogLocale("en-US")).isEqualTo("en_US");
    }
}
