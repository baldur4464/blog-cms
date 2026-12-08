package de.patrick.schmidt.blogcms.menu;

import de.patrick.schmidt.blogcms.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/** Label eines Menüeintrags in einer Sprache (ADR-020 Kapitel 6, Translation-Table-Modell). */
@Entity
@Table(name = "menu_item_translation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuItemTranslation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "menu_item_id", nullable = false)
    private MenuItem menuItem;

    @Column(nullable = false, length = 35)
    private String locale;

    @Column(nullable = false, length = 100)
    private String label;
}
