-- ADR-020 Kapitel 3 & 4: Seiten (OnePager) im Translation-Group-Modell mit Sektionen als JSONB

CREATE TABLE pages (
    id                      UUID         NOT NULL,
    locale                  VARCHAR(35)  NOT NULL,
    translation_group_id    UUID         NOT NULL,
    title                   VARCHAR(255) NOT NULL,
    slug                    VARCHAR(280) NOT NULL,
    seo_title               VARCHAR(255),
    seo_description         VARCHAR(500),
    sections                JSONB        NOT NULL DEFAULT '[]'::jsonb,
    sections_schema_version INT          NOT NULL DEFAULT 1,
    status                  VARCHAR(20)  NOT NULL,
    published_at            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ  NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_pages              PRIMARY KEY (id),
    CONSTRAINT uq_pages_locale_slug  UNIQUE (locale, slug),
    CONSTRAINT uq_pages_group_locale UNIQUE (translation_group_id, locale)
);

CREATE INDEX idx_pages_group         ON pages (translation_group_id);
CREATE INDEX idx_pages_status_locale ON pages (status, locale);
