package de.patrick.schmidt.blogcms.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordChangeRequiredFilterTest {

    @ParameterizedTest
    @CsvSource({
            "PUT,    /api/admin/v1/users/me/password,        false",
            "GET,    /api/admin/v1/users/me/password,        true",
            "GET,    /api/admin/v1/posts,                    true",
            "PUT,    /api/admin/v1/users/me/preferred-locale, true",
            "DELETE, /api/admin/v1/users/123,                true",
            "POST,   /api/auth/logout,                       false",
            "POST,   /api/auth/refresh,                      false",
            "GET,    /api/public/v1/posts,                   false",
            "GET,    /media/2026/10/x.png,                   false"
    })
    void onlyOwnPasswordChangeStaysAllowedInAdminApi(String method, String path, boolean blocked) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        assertThat(PasswordChangeRequiredFilter.isBlocked(request)).isEqualTo(blocked);
    }
}
