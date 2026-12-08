-- ADR-021 Kapitel 2 & 10: Metadaten, Abmessungen und Bildgrößen für die Mediathek

ALTER TABLE media ADD COLUMN title       VARCHAR(255);
ALTER TABLE media ADD COLUMN alt_text    VARCHAR(500);
ALTER TABLE media ADD COLUMN caption     VARCHAR(1000);
ALTER TABLE media ADD COLUMN description TEXT;
ALTER TABLE media ADD COLUMN width       INT;
ALTER TABLE media ADD COLUMN height      INT;
ALTER TABLE media ADD COLUMN variants    JSONB NOT NULL DEFAULT '{}'::jsonb;

-- Titel-Backfill: Originalname ohne Endung
UPDATE media
SET title = LEFT(COALESCE(NULLIF(regexp_replace(original_name, '\.[^.]*$', ''), ''), original_name), 255);

ALTER TABLE media ALTER COLUMN title SET NOT NULL;

CREATE INDEX idx_media_created_at ON media (created_at);
