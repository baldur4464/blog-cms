-- ADR-009 Patch: erzwungener Passwortwechsel (Bootstrap-Admin, Admin-Reset)
ALTER TABLE app_user ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT false;
