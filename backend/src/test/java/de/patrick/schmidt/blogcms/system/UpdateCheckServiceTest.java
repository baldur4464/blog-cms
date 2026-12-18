package de.patrick.schmidt.blogcms.system;

import de.patrick.schmidt.blogcms.config.UpdateCheckProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class UpdateCheckServiceTest {

    private static final String URL = "https://api.github.com/repos/baldur4464/blog-cms/releases/latest";

    private UpdateCheckProperties properties;
    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        properties = new UpdateCheckProperties();
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private UpdateCheckService service(String installed) {
        return new UpdateCheckService(properties, new CmsVersion(installed), builder);
    }

    private static String release(String tag, boolean prerelease) {
        return """
                {"tag_name": "%s", "html_url": "https://github.com/baldur4464/blog-cms/releases/tag/%s",
                 "draft": false, "prerelease": %s, "name": "x", "assets": []}
                """.formatted(tag, tag, prerelease);
    }

    @Test
    void reportsNewerRelease() {
        server.expect(requestTo(URL))
                .andExpect(header("User-Agent", "blog-cms"))
                .andRespond(withSuccess(release("v0.2.0", false), MediaType.APPLICATION_JSON));
        UpdateCheckService service = service("0.1.0");

        service.check();

        assertThat(service.availableUpdate()).hasValueSatisfying(u -> {
            assertThat(u.version()).isEqualTo("0.2.0");
            assertThat(u.url()).isEqualTo("https://github.com/baldur4464/blog-cms/releases/tag/v0.2.0");
        });
        server.verify();
    }

    @Test
    void sameOrOlderReleaseIsNoUpdate() {
        server.expect(requestTo(URL)).andRespond(withSuccess(release("v0.1.0", false), MediaType.APPLICATION_JSON));
        UpdateCheckService service = service("0.1.0");

        service.check();

        assertThat(service.availableUpdate()).isEmpty();
    }

    @Test
    void ignoresPrereleasesAndForeignLinks() {
        UpdateCheckService.GitHubRelease pre = new UpdateCheckService.GitHubRelease(
                "v0.3.0", "https://github.com/x", false, true);
        UpdateCheckService.GitHubRelease foreign = new UpdateCheckService.GitHubRelease(
                "v0.3.0", "javascript:alert(1)", false, false);
        UpdateCheckService.GitHubRelease preTag = new UpdateCheckService.GitHubRelease(
                "v0.3.0-rc.1", "https://github.com/x", false, false);
        var current = new CmsVersion("0.1.0").release().orElseThrow();

        assertThat(UpdateCheckService.evaluate(pre, current)).isEmpty();
        assertThat(UpdateCheckService.evaluate(foreign, current)).isEmpty();
        assertThat(UpdateCheckService.evaluate(preTag, current)).isEmpty();
        assertThat(UpdateCheckService.evaluate(null, current)).isEmpty();
    }

    @Test
    void errorsKeepLastKnownState() {
        server.expect(requestTo(URL)).andRespond(withSuccess(release("v0.2.0", false), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        UpdateCheckService service = service("0.1.0");

        service.check();
        service.check();   // z. B. Rate-Limit

        assertThat(service.availableUpdate()).map(UpdateCheckService.AvailableUpdate::version).hasValue("0.2.0");
        server.verify();
    }

    @Test
    void sendsNoRequestWhenDisabled() {
        properties.setEnabled(false);
        server.expect(never(), requestTo(URL));
        UpdateCheckService service = service("0.1.0");

        service.check();

        assertThat(service.availableUpdate()).isEmpty();
        server.verify();
    }

    @Test
    void sendsNoRequestForDevAndEdgeBuilds() {
        server.expect(never(), requestTo(URL));

        service(null).check();
        service("0.0.0+edge.5ca7157").check();
        service("0.2.0-SNAPSHOT").check();

        server.verify();
    }

    @Test
    void onlyPlainVersionsAreReleases() {
        assertThat(new CmsVersion("1.2.3").release()).isPresent();
        assertThat(new CmsVersion("0.0.0+edge.abc").release()).isEmpty();
        assertThat(new CmsVersion("1.0.0-rc.1").release()).isEmpty();
        assertThat(new CmsVersion(null).release()).isEmpty();
    }
}
