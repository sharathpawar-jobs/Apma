-- DEPLOYING/DEPLOYED/PLANNING/PLANNED were removed from ProjectStatus when
-- the simulated deployment capability was deleted (APMA no longer claims to
-- deploy - see the removed DeploymentService). Any existing row still
-- carrying one of those now-unmapped values fails to hydrate via Hibernate's
-- @Enumerated(EnumType.STRING) mapping, which breaks the entire project list
-- (findAll()) for every user the moment it hits that row - not just the
-- project that has it. Map them forward to the closest still-valid terminal
-- status: these projects had already completed assessment before anything
-- deploy-related happened to them.
UPDATE projects SET status = 'ASSESSED' WHERE status IN ('DEPLOYING', 'DEPLOYED', 'PLANNING', 'PLANNED');
