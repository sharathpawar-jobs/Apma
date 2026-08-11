# Deployment & Environment Promotion

## Environments

APMA runs a single live environment: **`apma-dev`** (ECS cluster/service, RDS,
S3 bucket, CloudFront distribution — all in `ap-south-1`, account
`915233244358`).

There is intentionally **no separate `apma-prod` infrastructure**. A fully
isolated prod (its own VPC, RDS instance, ALB, NAT gateways, ECS cluster)
would roughly double the AWS spend for this stack (~$650-700/month extra,
mostly NAT gateways + a second RDS instance + a second ALB) for an internal,
low-traffic tool where that isolation doesn't pay for itself. That tradeoff
was made deliberately — revisit it if traffic/criticality changes.

## What "promotion" means here instead

Since there's one environment, promotion is a **process**, not a second
environment: build → tag → push → deploy → verify → *then* mark the image as
promoted. That's what `scripts/deploy.sh` automates.

```bash
./scripts/deploy.sh backend    # build, push, deploy, health-check, tag :prod on success
./scripts/deploy.sh frontend   # build, sync to S3, invalidate CloudFront
./scripts/deploy.sh all        # both
```

Backend images in ECR (`apma-backend`) carry three tags after a deploy:
- a timestamp tag (`20260806000914`) — the specific build, for rollback
- `:latest` — most recent build, regardless of health
- `:prod` — most recent build that **passed the post-deploy health check**.
  Only advances if `/actuator/health` returns 200 after rollout. If a
  deploy's health check fails, `:prod` stays pointed at the last good image
  and the script exits non-zero instead of silently "promoting" a broken
  build.

## Rolling back

Find the last-good timestamp tag in ECR, or just use `:prod`:

```bash
aws ecs describe-task-definition --task-definition apma-dev --query taskDefinition > /tmp/td.json
# edit the image field to 915233244358.dkr.ecr.ap-south-1.amazonaws.com/apma-backend:prod
aws ecs register-task-definition --cli-input-json file:///tmp/td.json
aws ecs update-service --cluster apma-dev --service apma-dev --task-definition apma-dev:<new-revision> --force-new-deployment
```

## No CI/CD (by choice)

There's no CodePipeline/GitHub Actions wired up. Deploys are run by hand via
`scripts/deploy.sh` from a developer machine with AWS CLI access. This was an
explicit scope call, not an oversight — add CI/CD when manual deploys become
the bottleneck, not before.
