-- ADR-023 Kapitel 8: installierte Themes. Das aktive Theme steht in site_setting (theme.active).

CREATE TABLE theme (
    id           VARCHAR(50)  NOT NULL,
    name         VARCHAR(100) NOT NULL,
    version      VARCHAR(50)  NOT NULL,
    manifest     JSONB        NOT NULL,
    bundled      BOOLEAN      NOT NULL DEFAULT FALSE,
    installed_by UUID,
    installed_at TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_theme PRIMARY KEY (id),
    CONSTRAINT fk_theme_installed_by FOREIGN KEY (installed_by) REFERENCES app_user (id) ON DELETE SET NULL
);
