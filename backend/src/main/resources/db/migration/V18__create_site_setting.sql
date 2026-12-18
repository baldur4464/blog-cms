-- ADR-020 Kapitel 5: installationsweite Einstellungen (u. a. Startseite)

CREATE TABLE site_setting (
    key        VARCHAR(100) NOT NULL,
    value      TEXT         NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_site_setting PRIMARY KEY (key)
);
