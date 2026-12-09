-- ADR-024 Kapitel 8: alte Slugs veröffentlichter Inhalte → 301 auf die aktuelle URL.
-- target_id: Post- bzw. Seiten-Zeile (je Sprache) oder Kategorie (mit locale).
-- Kein FK, weil das Ziel je nach entity_type in einer anderen Tabelle liegt.

CREATE TABLE slug_redirect (
    id          UUID         NOT NULL DEFAULT gen_random_uuid(),
    entity_type VARCHAR(20)  NOT NULL,
    locale      VARCHAR(35)  NOT NULL,
    old_slug    VARCHAR(280) NOT NULL,
    target_id   UUID         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT pk_slug_redirect PRIMARY KEY (id),
    CONSTRAINT ck_slug_redirect_type CHECK (entity_type IN ('POST', 'PAGE', 'CATEGORY')),
    CONSTRAINT uq_slug_redirect UNIQUE (entity_type, locale, old_slug)
);

CREATE INDEX idx_slug_redirect_target ON slug_redirect (entity_type, target_id);
