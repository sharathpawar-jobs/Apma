#!/usr/bin/env bash
# Promote the current working tree to apma-dev (the only running APMA
# environment - see README/DEPLOY.md for why there's no separate infra-level
# "prod").
#
# This is the formalized version of the manual promotion steps used to ship
# the 2026-08 bug-fix release: build -> tag -> push -> register task def ->
# deploy -> wait for health -> only THEN move the ":prod" image tag forward.
# No CI/CD, no new AWS infrastructure - just a repeatable script, by design
# (cost-conscious call for a low-traffic internal tool).
#
# Usage:
#   ./scripts/deploy.sh [backend|frontend|all]
#
# Requires: docker, aws cli (authenticated), node, npm.
set -euo pipefail

TARGET="${1:-all}"
REGION="ap-south-1"
ACCOUNT_ID="915233244358"
ECR_REPO="$ACCOUNT_ID.dkr.ecr.$REGION.amazonaws.com/apma-backend"
CLUSTER="apma-dev"
SERVICE="apma-dev"
FAMILY="apma-dev"
S3_BUCKET="apma-dev-frontend"
CLOUDFRONT_DIST_ID="E1KOBOMTJXY0W8"
ALB_HEALTH_URL="http://apma-dev-1543321500.$REGION.elb.amazonaws.com/actuator/health"

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SCRATCH="${TMPDIR:-/tmp}/apma-deploy-$$"
mkdir -p "$SCRATCH"
trap 'rm -rf "$SCRATCH"' EXIT

# On Git Bash/MSYS, node and `aws --cli-input-json file://...` interpret
# leading-slash paths as Windows-drive-relative (not the same location bash's
# own /tmp resolves to), so a bare $SCRATCH path silently points at the wrong
# file for them. cygpath -m gives the C:/-style form both understand; on
# real Unix there's no cygpath, so SCRATCH is already correct as-is.
if command -v cygpath >/dev/null 2>&1; then
  SCRATCH_WIN="$(cygpath -m "$SCRATCH")"
else
  SCRATCH_WIN="$SCRATCH"
fi

log() { echo "[deploy] $*"; }

deploy_backend() {
  local tag
  tag="$(date +%Y%m%d%H%M%S)"
  log "Building backend image (tag: $tag)"

  aws ecr get-login-password --region "$REGION" \
    | docker login --username AWS --password-stdin "$ACCOUNT_ID.dkr.ecr.$REGION.amazonaws.com" >/dev/null

  docker build \
    -t "$ECR_REPO:$tag" \
    -t "$ECR_REPO:latest" \
    "$ROOT_DIR/backend"

  log "Pushing $ECR_REPO:$tag"
  docker push "$ECR_REPO:$tag" >/dev/null
  docker push "$ECR_REPO:latest" >/dev/null

  log "Fetching current task definition"
  aws ecs describe-task-definition --task-definition "$FAMILY" --region "$REGION" \
    --query "taskDefinition" > "$SCRATCH/taskdef_current.json"

  node -e "
    const fs = require('fs');
    const td = JSON.parse(fs.readFileSync('$SCRATCH_WIN/taskdef_current.json', 'utf8'));
    delete td.taskDefinitionArn; delete td.revision; delete td.status;
    delete td.requiresAttributes; delete td.compatibilities;
    delete td.registeredAt; delete td.registeredBy;
    td.containerDefinitions[0].image = '$ECR_REPO:$tag';
    fs.writeFileSync('$SCRATCH_WIN/taskdef_new.json', JSON.stringify(td, null, 2));
  "

  log "Registering new task definition revision"
  local new_rev
  new_rev=$(aws ecs register-task-definition --region "$REGION" \
    --cli-input-json "file://$SCRATCH_WIN/taskdef_new.json" \
    --query "taskDefinition.revision" --output text)
  log "Registered $FAMILY:$new_rev"

  log "Deploying $FAMILY:$new_rev to service $SERVICE"
  aws ecs update-service --cluster "$CLUSTER" --service "$SERVICE" \
    --task-definition "$FAMILY:$new_rev" --force-new-deployment --region "$REGION" >/dev/null

  log "Waiting for service to stabilize (this can take a few minutes)..."
  aws ecs wait services-stable --cluster "$CLUSTER" --services "$SERVICE" --region "$REGION"

  log "Verifying health endpoint"
  local http_code
  http_code=$(curl -s -o /dev/null -w "%{http_code}" "$ALB_HEALTH_URL")
  if [ "$http_code" != "200" ]; then
    log "HEALTH CHECK FAILED (HTTP $http_code). NOT promoting :prod tag."
    log "Investigate before retrying - the bad revision is already live on apma-dev."
    exit 1
  fi

  log "Health check OK - promoting $ECR_REPO:$tag to :prod"
  docker tag "$ECR_REPO:$tag" "$ECR_REPO:prod"
  docker push "$ECR_REPO:prod" >/dev/null

  log "Backend deploy complete. Live image: $ECR_REPO:$tag (also tagged :prod)"
}

deploy_frontend() {
  log "Building frontend (uses frontend/.env.production)"
  (cd "$ROOT_DIR/frontend" && npm run build)

  # Vite content-hashes filenames under assets/ (e.g. index-Ab12Cd.js), so those
  # are safe to cache forever - a new build never reuses an old filename.
  # index.html (and any other root file) is NOT hashed, so it must never be
  # cached - otherwise a browser/CDN can keep serving an old index.html that
  # references assets/ files a later --delete has already removed, which is
  # what caused the "app looks broken/blank" issue after a deploy.
  log "Syncing hashed assets (long-cache, immutable)"
  aws s3 sync "$ROOT_DIR/frontend/dist/assets" "s3://$S3_BUCKET/assets" \
    --cache-control "public, max-age=31536000, immutable" --region "$REGION"

  log "Syncing entry files (no-cache)"
  aws s3 sync "$ROOT_DIR/frontend/dist" "s3://$S3_BUCKET" \
    --exclude "assets/*" \
    --cache-control "no-cache, no-store, must-revalidate" --region "$REGION"

  log "Removing orphaned files from previous builds"
  aws s3 sync "$ROOT_DIR/frontend/dist" "s3://$S3_BUCKET" --delete --region "$REGION"

  log "Invalidating CloudFront cache"
  aws cloudfront create-invalidation --distribution-id "$CLOUDFRONT_DIST_ID" --paths "/*" >/dev/null

  log "Frontend deploy complete."
}

case "$TARGET" in
  backend) deploy_backend ;;
  frontend) deploy_frontend ;;
  all) deploy_backend; deploy_frontend ;;
  *) echo "Usage: $0 [backend|frontend|all]"; exit 1 ;;
esac

log "Done."
