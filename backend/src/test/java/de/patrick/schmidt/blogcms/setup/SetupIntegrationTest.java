package de.patrick.schmidt.blogcms.setup;

import de.patrick.schmidt.blogcms.TestcontainersConfiguration;
import de.patrick.schmidt.blogcms.user.Role;
import de.patrick.schmidt.blogcms.user.User;
import de.patrick.schmidt.blogcms.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Einrichtungsassistent gegen eine frische Datenbank ohne Benutzer (ADR-026 Kapitel 6). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.security.jwt.secret=test-secret-for-integration-tests-0123456789",
        "app.bootstrap.enabled=true",
        "app.bootstrap.admin.password=",
        "app.setup.token=test-setup-token",
        "app.storage.location=${java.io.tmpdir}/blog-cms-test-storage-setup"
})
@Import(TestcontainersConfiguration.class)
class SetupIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    UserRepository users;

    @Test
    void setupCreatesAdminOnceAndLogsIn() throws Exception {
        // Ohne Bootstrap-Passwort gibt es keinen Benutzer, der Assistent ist offen
        assertThat(users.count()).isZero();
        HttpResponse<String> status = get("/api/setup/v1/status");
        assertThat(status.statusCode()).isEqualTo(200);
        assertThat(json.readTree(status.body()).get("required").asBoolean()).isTrue();

        // Falscher Token
        HttpResponse<String> wrong = post(request("wrong-token"));
        assertThat(wrong.statusCode()).isEqualTo(403);
        assertThat(users.count()).isZero();

        // Ungültige Eingaben
        Map<String, Object> invalid = request("test-setup-token");
        invalid.put("password", "short");
        assertThat(post(invalid).statusCode()).isEqualTo(400);

        // Einrichtung
        HttpResponse<String> ok = post(request(" test-setup-token "));
        assertThat(ok.statusCode()).isEqualTo(200);
        JsonNode body = json.readTree(ok.body());
        assertThat(body.get("accessToken").asString()).isNotBlank();
        assertThat(body.get("passwordChangeRequired").asBoolean()).isFalse();
        assertThat(ok.headers().allValues("set-cookie")).anyMatch(c -> c.startsWith("refresh_token="));

        User admin = users.findByUsername("owner").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isMustChangePassword()).isFalse();
        assertThat(admin.getPreferredLocale()).isEqualTo("en");

        // Website-Titel in der Default-Sprache
        JsonNode site = json.readTree(get("/api/public/v1/site").body());
        assertThat(site.get("title").asString()).isEqualTo("My Site");
        assertThat(site.get("tagline").asString()).isEqualTo("Notes");

        // Danach geschlossen, auch mit gültigem Token
        assertThat(json.readTree(get("/api/setup/v1/status").body()).get("required").asBoolean()).isFalse();
        assertThat(post(request("test-setup-token")).statusCode()).isEqualTo(404);
        assertThat(users.count()).isEqualTo(1);
    }

    private Map<String, Object> request(String token) {
        return new java.util.HashMap<>(Map.of(
                "token", token,
                "username", "owner",
                "email", "owner@example.test",
                "password", "a-long-password",
                "siteTitle", "My Site",
                "tagline", "Notes",
                "adminLocale", "en"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(Map<String, Object> body) throws Exception {
        return http.send(HttpRequest.newBuilder(uri("/api/setup/v1"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
