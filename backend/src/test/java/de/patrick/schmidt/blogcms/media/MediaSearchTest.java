package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MediaSearchTest {

    @Test
    void defaultSortIsNewestFirst() {
        assertThat(MediaSearch.sort(null).getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(MediaSearch.sort("").getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void acceptsWhitelistedSorts() {
        assertThat(MediaSearch.sort("title,asc").getOrderFor("title").isIgnoreCase()).isTrue();
        assertThat(MediaSearch.sort("size, desc").getOrderFor("size").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(MediaSearch.sort("createdAt,asc").getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void rejectsUnknownSort() {
        assertThatThrownBy(() -> MediaSearch.sort("uploadedBy.password,asc")).isInstanceOf(BusinessException.class);
    }

    @Test
    void escapesLikeWildcards() {
        assertThat(MediaSearch.escapeLike("50%_a\\b")).isEqualTo("50\\%\\_a\\\\b");
    }

    @Test
    void defaultTitleStripsExtension() {
        assertThat(MediaService.defaultTitle("Urlaub am Meer.final.jpg", "x.jpg")).isEqualTo("Urlaub am Meer.final");
        assertThat(MediaService.defaultTitle(".hidden", "x.jpg")).isEqualTo(".hidden");
        assertThat(MediaService.defaultTitle(null, "abc.png")).isEqualTo("abc");
        assertThat(MediaService.defaultTitle("a".repeat(300) + ".png", "x")).hasSize(255);
    }

    @Test
    void usageBaseUrlMatchesOriginalAndVariants() {
        assertThat(MediaUsageService.baseUrl("/media/2026/12/abc.jpg")).isEqualTo("/media/2026/12/abc");
        assertThat(MediaUsageService.baseUrl("/media/2026.12/abc")).isEqualTo("/media/2026.12/abc");
    }
}
