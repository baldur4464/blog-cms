-- ADR-020 Kapitel 6: Menüs je Position, verschachtelt, mit übersetzbaren Labels

CREATE TABLE menu_item (
    id                   UUID          NOT NULL,
    location             VARCHAR(50)   NOT NULL,
    parent_id            UUID,
    position             INT           NOT NULL,
    target_type          VARCHAR(20)   NOT NULL,
    target_page_group_id UUID,
    target_category_id   UUID,
    target_url           VARCHAR(2000),
    target_anchor        VARCHAR(100),
    open_in_new_tab      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ   NOT NULL,
    updated_at           TIMESTAMPTZ   NOT NULL,

    CONSTRAINT pk_menu_item          PRIMARY KEY (id),
    CONSTRAINT fk_menu_item_parent   FOREIGN KEY (parent_id) REFERENCES menu_item (id) ON DELETE CASCADE,
    -- Gelöschte Kategorie → Ziel fehlt → Eintrag wird öffentlich ausgeblendet (ADR-020 Kapitel 6)
    CONSTRAINT fk_menu_item_category FOREIGN KEY (target_category_id) REFERENCES categories (id) ON DELETE SET NULL
);

CREATE INDEX idx_menu_item_tree ON menu_item (location, parent_id, position);

CREATE TABLE menu_item_translation (
    id           UUID         NOT NULL,
    menu_item_id UUID         NOT NULL,
    locale       VARCHAR(35)  NOT NULL,
    label        VARCHAR(100) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_menu_item_translation   PRIMARY KEY (id),
    CONSTRAINT fk_menu_item_tr_item       FOREIGN KEY (menu_item_id) REFERENCES menu_item (id) ON DELETE CASCADE,
    CONSTRAINT uq_menu_item_tr_item_locale UNIQUE (menu_item_id, locale)
);

CREATE INDEX idx_menu_item_tr_item ON menu_item_translation (menu_item_id);
