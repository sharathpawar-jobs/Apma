-- Sprint 7: Multi-Tenant RBAC - Add owner tracking to projects
ALTER TABLE projects ADD COLUMN IF NOT EXISTS owner_id VARCHAR(255);
ALTER TABLE projects ADD COLUMN IF NOT EXISTS owner_email VARCHAR(255);
ALTER TABLE projects ADD COLUMN IF NOT EXISTS visibility VARCHAR(20) DEFAULT 'PRIVATE';

-- Index for owner-based queries
CREATE INDEX IF NOT EXISTS idx_projects_owner_id ON projects(owner_id);
CREATE INDEX IF NOT EXISTS idx_projects_visibility ON projects(visibility);

-- Backfill existing projects with admin owner
UPDATE projects SET owner_id = '21532d8a-30b1-70ca-e26b-c349c230317b', owner_email = 'admin@apma.dev', visibility = 'PRIVATE' WHERE owner_id IS NULL;