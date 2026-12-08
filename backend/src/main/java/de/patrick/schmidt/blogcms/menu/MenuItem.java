package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.common.BaseEntity;
import de.patrick.schmidt.blogcms.link.LinkTarget;
import de.patrick.schmidt.blogcms.link.LinkType;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Eintrag eines Menüs an einer Position (ADR-020 Kapitel 6). Ein Baum je Position für
 * alle Sprachen; Labels liegen in {@link MenuItemTranslation}.
 */
@Entity
@Table(name = "menu_item")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuItem extends BaseEntity {

    @Column(nullable = false, length = 50)
    private String location;

    /** Übergeordneter Eintrag; {@code null} = oberste Ebene. */
    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private LinkType targetType;

    @Column(name = "target_page_group_id")
    private UUID targetPageGroupId;

    @Column(name = "target_category_id")
    private UUID targetCategoryId;

    @Column(name = "target_url", length = 2000)
    private String targetUrl;

    @Column(name = "target_anchor", length = 100)
    private String targetAnchor;

    @Column(name = "open_in_new_tab", nullable = false)
    private boolean openInNewTab;

    @OneToMany(mappedBy = "menuItem", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MenuItemTranslation> translations = new ArrayList<>();

    public LinkTarget target() {
        return new LinkTarget(targetType, targetPageGroupId, targetCategoryId, targetUrl, targetAnchor);
    }

    public void applyTarget(LinkTarget target) {
        this.targetType = target.type();
        this.targetPageGroupId = target.pageGroupId();
        this.targetCategoryId = target.categoryId();
        this.targetUrl = target.url();
        this.targetAnchor = target.anchor();
    }
}
