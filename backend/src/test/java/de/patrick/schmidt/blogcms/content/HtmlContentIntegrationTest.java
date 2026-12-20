package de.patrick.schmidt.blogcms.content;

import de.patrick.schmidt.blogcms.TestcontainersConfiguration;
import de.patrick.schmidt.blogcms.common.exception.ValidationException;
import de.patrick.schmidt.blogcms.post.PostService;
import de.patrick.schmidt.blogcms.post.dto.CreatePostRequest;
import de.patrick.schmidt.blogcms.user.Role;
import de.patrick.schmidt.blogcms.user.User;
import de.patrick.schmidt.blogcms.user.UserRepository;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** HTML-Inhalte gegen eine echte Datenbank (ADR-027): Bereinigung, Suche, Migration. */
@SpringBootTest(properties = {
        "app.security.jwt.secret=test-secret-for-integration-tests-0123456789",
        "app.bootstrap.enabled=true",
        "app.bootstrap.admin.password=test-admin-password",
        "app.storage.location=${java.io.tmpdir}/blog-cms-test-storage-content"
})
@Import(TestcontainersConfiguration.class)
class HtmlContentIntegrationTest {

    @Autowired
    PostService posts;

    @Autowired
    UserRepository users;

    @Autowired
    JsonMapper json;

    @Autowired
    DataSource dataSource;

    @Autowired
    JdbcClient jdbc;

    private CreatePostRequest request(String content) {
        return json.convertValue(Map.of("title", "Beitrag", "locale", "de", "content", content), CreatePostRequest.class);
    }

    private User admin() {
        return users.findAll().stream().filter(u -> u.getRole() == Role.ADMIN).findFirst().orElseThrow();
    }

    private long hits(String q) {
        return posts.findAll(null, q, PageRequest.of(0, 10)).totalElements();
    }

    @Test
    void contentIsSanitizedAndSearchIgnoresMarkup() {
        var created = posts.create(request("<p onclick=\"x()\">Ein <strong>Apfel</strong><script>alert(1)</script></p>"), admin());

        assertThat(posts.findById(created.id()).content()).isEqualTo("<p>Ein <strong>Apfel</strong></p>");
        assertThat(hits("ein apfel")).isEqualTo(1);
        assertThat(hits("strong")).isZero();
    }

    @Test
    void contentWithoutTextOrImageIsRejected() {
        assertThatThrownBy(() -> posts.create(request("<p></p><script>alert(1)</script>"), admin()))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void migrationRefusesDatabasesWithExistingContent() {
        jdbc.sql("CREATE SCHEMA old_content").update();
        flyway("24").migrate();
        jdbc.sql("""
                INSERT INTO old_content.pages (id, locale, translation_group_id, title, slug, status, created_at, updated_at)
                VALUES (gen_random_uuid(), 'de', gen_random_uuid(), 'Alt', 'alt', 'DRAFT', now(), now())""").update();

        assertThatThrownBy(() -> flyway("25").migrate())
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("cannot convert existing Markdown");
        assertThat(flyway("25").info().current().getVersion().getVersion()).isEqualTo("24");
    }

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(dataSource).schemas("old_content").defaultSchema("old_content")
                .target(target).load();
    }
}
