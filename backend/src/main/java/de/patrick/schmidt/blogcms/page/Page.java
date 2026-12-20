package de.patrick.schmidt.blogcms.page;

import de.patrick.schmidt.blogcms.common.BaseEntity;
import de.patrick.schmidt.blogcms.media.Media;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Redaktionelle Seite aus Sektionen (ADR-020 Kapitel 3). Jede Sprachversion ist eine
 * eigene Zeile, verbunden über {@code translationGroupId} (ADR-018 Kapitel 5).
 */
@Entity
@Table(name = "pages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Page extends BaseEntity {

    /** Aktuelle Version des Sektionsschemas (ADR-020 Kapitel 4); 2 = HTML statt Markdown (ADR-027). */
    public static final int SECTIONS_SCHEMA_VERSION = 2;

    @Column(nullable = false, length = 35)
    private String locale;

    @Column(name = "translation_group_id", nullable = false)
    private UUID translationGroupId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 280)
    private String slug;

    @Column(length = 255)
    private String seoTitle;

    @Column(length = 500)
    private String seoDescription;

    /** Vorschaubild für Link-Vorschauen (ADR-024 Kapitel 4); leer = erstes Hero-Bild, sonst Site-Default. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "og_image_media_id")
    private Media ogImageMedia;

    @Column(nullable = false)
    @Builder.Default
    private boolean noindex = false;

    /** Sektionen als JSON-Array; (De-)Serialisierung übernimmt {@link de.patrick.schmidt.blogcms.page.section.SectionCodec}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private String sections = "[]";

    @Column(name = "sections_schema_version", nullable = false)
    @Builder.Default
    private int sectionsSchemaVersion = SECTIONS_SCHEMA_VERSION;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PageStatus status;

    @Column
    private Instant publishedAt;
}
