-- Real, honest "Deployment-Ready Package" tracking - APMA never deploys, so
-- this records generation/validation facts about the Terraform package it
-- produced, never a deployment outcome. Replaces the removed
-- PLANNING/DEPLOYING/DEPLOYED project statuses, which backed a simulated
-- "apply" capability that has been deleted.
ALTER TABLE projects ADD COLUMN IF NOT EXISTS terraform_generated_at TIMESTAMP;
ALTER TABLE projects ADD COLUMN IF NOT EXISTS terraform_resource_count INTEGER;
ALTER TABLE projects ADD COLUMN IF NOT EXISTS terraform_validated BOOLEAN;
