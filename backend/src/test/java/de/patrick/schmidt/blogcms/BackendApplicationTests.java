package de.patrick.schmidt.blogcms;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Startet die komplette Anwendung gegen eine frische Datenbank: Flyway-Migrationen,
 * Hibernate-Validierung ({@code ddl-auto: validate}) und Bean-Verdrahtung.
 */
@SpringBootTest(properties = {
        "app.security.jwt.secret=test-secret-for-integration-tests-0123456789",
        "app.bootstrap.enabled=false",
        "app.storage.location=${java.io.tmpdir}/blog-cms-test-storage"
})
@Import(TestcontainersConfiguration.class)
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
