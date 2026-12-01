-- Preserve obsolete assignments rather than deleting historical rows.
ALTER TABLE crm_entitlements ADD COLUMN IF NOT EXISTS archived INT NOT NULL DEFAULT 0;
