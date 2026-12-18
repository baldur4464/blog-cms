package de.patrick.schmidt.blogcms.adminui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AdminUiControllerTest {

    @Test
    void rejectsPathsOutsideTheAdmin() {
        assertThat(AdminUiController.isSafe("assets/index-abc.js")).isTrue();
        assertThat(AdminUiController.isSafe("posts/1/edit")).isTrue();
        assertThat(AdminUiController.isSafe("")).isTrue();
        assertThat(AdminUiController.isSafe("../application.yml")).isFalse();
        assertThat(AdminUiController.isSafe("assets/../../x")).isFalse();
        assertThat(AdminUiController.isSafe("./index.html")).isFalse();
        assertThat(AdminUiController.isSafe("/etc/passwd")).isFalse();
        assertThat(AdminUiController.isSafe("assets\\x.js")).isFalse();
    }

    @Test
    void appRoutesHaveNoExtension() {
        assertThat(AdminUiController.hasExtension("assets/index-abc.js")).isTrue();
        assertThat(AdminUiController.hasExtension("favicon.svg")).isTrue();
        assertThat(AdminUiController.hasExtension("posts/1/edit")).isFalse();
        assertThat(AdminUiController.hasExtension("")).isFalse();
        assertThat(AdminUiController.hasExtension("settings/.hidden")).isFalse();
    }
}
