-- Centralized target-platform model: every screen (assessment, architecture
-- diagram, modernization map, terraform generation) now branches off this one
-- column instead of hardcoding ECS terminology independently. Defaults to
-- ECS_FARGATE so existing rows keep today's behavior unchanged.
ALTER TABLE projects ADD COLUMN IF NOT EXISTS target_platform VARCHAR(20) NOT NULL DEFAULT 'ECS_FARGATE';

-- Safe, truncated failure summary surfaced on the Retry UI - previously the
-- pipeline just flipped to FAILED with no captured reason.
ALTER TABLE projects ADD COLUMN IF NOT EXISTS failure_reason TEXT;
