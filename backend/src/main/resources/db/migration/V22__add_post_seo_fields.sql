-- ADR-024 Kapitel 4: SEO-Felder je Sprachversion eines Posts
ALTER TABLE posts ADD COLUMN seo_title VARCHAR(255);
ALTER TABLE posts ADD COLUMN seo_description VARCHAR(500);
ALTER TABLE posts ADD COLUMN og_image_media_id UUID;
ALTER TABLE posts ADD COLUMN noindex BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE posts ADD CONSTRAINT fk_posts_og_image_media
    FOREIGN KEY (og_image_media_id) REFERENCES media (id) ON DELETE SET NULL;
