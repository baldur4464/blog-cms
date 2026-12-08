package de.patrick.schmidt.blogcms.theme;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** Installiertes Theme (ADR-023 Kapitel 8). Die Dateien liegen unter {@code storage/themes/{id}/}. */
@Entity
@Table(name = "theme")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Theme {

    /** = {@code id} aus dem Manifest. */
    @Id
    @Column(length = 50)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String version;

    /** Vollständiges {@code theme.json}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String manifest;

    /** Mit dem CMS ausgeliefert (ADR-023 Kapitel 6) – nicht löschbar. */
    @Column(nullable = false)
    private boolean bundled;

    @Column(name = "installed_by")
    private UUID installedBy;

    @Column(nullable = false)
    private Instant installedAt;

    @Column(nullable = false)
    private Instant updatedAt;
}
