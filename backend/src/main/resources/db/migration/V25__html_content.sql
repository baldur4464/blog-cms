-- ADR-027: Inhalte sind HTML statt Markdown. Vorhandene Inhalte werden nicht umgewandelt;
-- statt sie still unlesbar zu machen, bricht die Migration ab (wird vollständig zurückgerollt).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM posts) OR EXISTS (SELECT 1 FROM pages) THEN
        RAISE EXCEPTION 'blog-cms 0.3 stores content as HTML and cannot convert existing Markdown posts or pages (ADR-027). Reset the database, or stay on 0.2.';
    END IF;
END $$;

-- Reiner Text für die Suche
ALTER TABLE posts ADD COLUMN content_text TEXT;

ALTER TABLE pages ALTER COLUMN sections_schema_version SET DEFAULT 2;
