package de.patrick.schmidt.blogcms.post;

import de.patrick.schmidt.blogcms.category.Category;
import de.patrick.schmidt.blogcms.common.BaseEntity;
import de.patrick.schmidt.blogcms.media.Media;
import de.patrick.schmidt.blogcms.tag.Tag;
import de.patrick.schmidt.blogcms.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "posts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Post extends BaseEntity {

    @Column(nullable = false, length = 35)
    private String locale;

    @Column(name = "translation_group_id", nullable = false)
    private UUID translationGroupId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 280)
    private String slug;

    @Column(length = 500)
    private String excerpt;

    /** Bereinigtes HTML (ADR-027). */
    @Column(columnDefinition = "TEXT")
    private String content;

    /** Reiner Text aus {@link #content} für die Suche; wird beim Speichern mitgeschrieben. */
    @Column(name = "content_text", columnDefinition = "TEXT")
    private String contentText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostStatus status;

    @Column
    private Instant publishedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cover_media_id")
    private Media coverMedia;

    /** SEO-Felder (ADR-024 Kapitel 4); leer = Fallback auf Titel bzw. Auszug. */
    @Column(length = 255)
    private String seoTitle;

    @Column(length = 500)
    private String seoDescription;

    /** Vorschaubild für Link-Vorschauen; leer = Titelbild, sonst Site-Default. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "og_image_media_id")
    private Media ogImageMedia;

    @Column(nullable = false)
    @Builder.Default
    private boolean noindex = false;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "post_tags",
        joinColumns = @JoinColumn(name = "post_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    @Builder.Default
    private List<Tag> tags = new ArrayList<>();
}
