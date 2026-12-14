-- ADR-024 Kapitel 4: Vorschaubild und noindex je Sprachversion einer Seite
ALTER TABLE pages ADD COLUMN og_image_media_id UUID;
ALTER TABLE pages ADD COLUMN noindex BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE pages ADD CONSTRAINT fk_pages_og_image_media
    FOREIGN KEY (og_image_media_id) REFERENCES media (id) ON DELETE SET NULL;
