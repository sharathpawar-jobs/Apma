-- Second, isolated Bedrock call's output: per-candidate microservices detail,
-- structured code-quality findings, and richer per-phase roadmap. Kept as its
-- own column (not merged into detailed_findings) - clean separation of the
-- always-present base assessment from this best-effort deep dive, which may
-- be null if the second call failed (never fails the base assessment).
ALTER TABLE assessments ADD COLUMN IF NOT EXISTS deep_findings jsonb;
