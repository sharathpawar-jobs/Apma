-- 19-category assessment overhaul: additive jsonb columns for the Executive
-- Dashboard scores and the detailed per-category findings blob. Nullable,
-- no backfill - existing assessments simply have no detail until re-run.
ALTER TABLE assessments ADD COLUMN IF NOT EXISTS scores jsonb;
ALTER TABLE assessments ADD COLUMN IF NOT EXISTS detailed_findings jsonb;
