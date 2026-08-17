-- Per-project GitHub credentials (P0 security fix): replaces the single
-- shared GITHUB_TOKEN used for every clone. Admin-role users (internal
-- testing) keep using the shared token; non-admin (real client) projects
-- store their own encrypted PAT, scoped to just that project's repository.
ALTER TABLE projects ADD COLUMN IF NOT EXISTS use_shared_credential BOOLEAN;
ALTER TABLE projects ADD COLUMN IF NOT EXISTS repository_token_encrypted TEXT;
