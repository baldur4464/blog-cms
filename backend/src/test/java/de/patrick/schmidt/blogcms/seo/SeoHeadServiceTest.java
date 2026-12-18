package de.patrick.schmidt.blogcms.seo;

import de.patrick.schmidt.blogcms.seo.dto.SeoHead;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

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

    @Test
    void redirectKeepsQueryButNotFragment() {
        SeoHead moved = new SeoHead(301, "/de/blog/neu", null, null, null, null, "de", null, null, null, null, null, null);
        assertThat(SeoHeadService.withQuery(moved, "/de/blog/alt").location()).isEqualTo("/de/blog/neu");
        assertThat(SeoHeadService.withQuery(moved, "/de/blog/alt?utm=x&page=2").location()).isEqualTo("/de/blog/neu?utm=x&page=2");
        assertThat(SeoHeadService.withQuery(moved, "/de/blog/alt?utm=x#top").location()).isEqualTo("/de/blog/neu?utm=x");
        assertThat(SeoHeadService.withQuery(moved, "/de/blog/alt?").location()).isEqualTo("/de/blog/neu");
    }

    @Test
    void stripsQueryAndFragmentFromPath() {
        assertThat(SeoHeadService.pathOnly("/de/blog")).isEqualTo("/de/blog");
        assertThat(SeoHeadService.pathOnly("/de/blog?page=2#top")).isEqualTo("/de/blog");
        assertThat(SeoHeadService.pathOnly("/de/blog#top?x")).isEqualTo("/de/blog");
        assertThat(SeoHeadService.pathOnly("?x")).isEmpty();
    }

    @Test
    @Timeout(2)
    void handlesLongCraftedPathsQuickly() {
        String hashes = "#".repeat(200_000) + "\nx";
        assertThat(SeoHeadService.pathOnly(hashes)).isEmpty();
        assertThat(SeoHeadService.pageParam("/?" + hashes)).isEqualTo(1);
    }
}
