package de.patrick.schmidt.blogcms.media;

import de.patrick.schmidt.blogcms.common.BaseEntity;
import de.patrick.schmidt.blogcms.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "media")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Media extends BaseEntity {

    @Column(nullable = false, length = 255)
    private String filename;

    @Column(nullable = false, length = 255)
    private String originalName;

    @Column(nullable = false, length = 127)
    private String mimeType;

    @Column(nullable = false)
    private Long size;

    @Column(nullable = false, length = 512)
    private String url;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    // ── Metadaten (ADR-021 Kapitel 2) ───────────────────────────────────────

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 500)
    private String altText;

    @Column(length = 1000)
    private String caption;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** Nur Bilder; {@code null}, wenn nicht ermittelbar. */
    private Integer width;

    private Integer height;

    /** Erzeugte Bildgrößen, Schlüssel = Größenname aus {@code app.storage.image-sizes}. */
    @Convert(converter = MediaVariantsConverter.class)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, MediaVariant> variants = new LinkedHashMap<>();

    public boolean isImage() {
        return mimeType != null && mimeType.startsWith("image/");
    }

    /** Relativer Storage-Pfad des Originals ({@code url} = "/" + Pfad, siehe {@link MediaService}). */
    public String storagePath() {
        return url.substring(1);
    }
}
