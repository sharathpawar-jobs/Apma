# Design Document: Modernization Platform Core Features

## Overview

The Modernize Platform is an AI-powered application modernization service that guides engineering
teams through the complete lifecycle of modernizing a legacy codebase to AWS. The full pipeline is:

**Paste Git URL → Create Project → Clone → Analyze → AI Assessment → Cost Estimation → Terraform Generation → Migration Guide**

The system is deployed on AWS:
- **Frontend**: React/TypeScript SPA served from Amazon S3 + CloudFront
- **Backend**: Spring Boot 3.2 / Java 21 on ECS Fargate, package `com.modernize.platform`
- **Database**: RDS PostgreSQL (Flyway migrations)
- **AI**: Amazon Bedrock (Claude 3.5 Sonnet, `BedrockRuntimeClient`)
- **Auth**: Amazon Cognito → Spring Security OAuth2 JWT resource server

This document describes the architecture, the gaps between what is currently implemented and what
the requirements specify, and the correctness properties that must hold for the system to be correct.

---

## Architecture

### System Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                         User Browser                                 │
└────────────────────────────┬────────────────────────────────────────┘
                             │ HTTPS
                             ▼
┌─────────────────────────────────────────────────────────────────────┐
│  Amazon CloudFront (+ S3 Origin for React SPA)                      │
│  - Enforces HTTPS                                                    │
│  - Error page redirect → index.html (SPA client-side routing)       │
│  - Origin: S3 bucket (static build artifacts)                       │
└────────────────────────────┬────────────────────────────────────────┘
                             │ REST API calls (Authorization: Bearer <JWT>)
                             ▼
┌─────────────────────────────────────────────────────────────────────┐
│  Application Load Balancer                                           │
└────────────────────────────┬────────────────────────────────────────┘
                             │
                             ▼
┌─────────────────────────────────────────────────────────────────────┐
│  ECS Fargate — Spring Boot 3.2 / Java 21                            │
│  com.modernize.platform                                              │
│                                                                      │
│  Controllers          Services                  Async Workers        │
│  ─────────────────    ──────────────────────    ───────────────────  │
│  ProjectController    ProjectService            GitAnalyzerService   │
│  AnalysisController   GitAnalyzerService  ───►  @Async analysis      │
│  AIController         AIAssessmentService ───►  @Async assessment    │
│  ReportController     CostEstimationService     PipelineOrchestration│
│  InfrastructureCtrl   TerraformService                               │
│  DeploymentController PipelineOrchestrationSvc                      │
└──────┬──────────────────────┬──────────────────────┬────────────────┘
       │                      │                      │
       ▼                      ▼                      ▼
┌─────────────┐    ┌─────────────────┐    ┌────────────────────────┐
│ RDS          │    │ Amazon Bedrock   │    │ Local Workspace         │
│ PostgreSQL   │    │ Claude 3.5 Sonnet│    │ ./workspaces/{projectId}│
│ (Flyway)     │    │ (BedrockRuntime  │    │ (temp clone dir,        │
│              │    │  Client)         │    │  deleted after analysis)│
└─────────────┘    └─────────────────┘    └────────────────────────┘

Auth flow:
  Cognito User Pool → JWT issued → Frontend stores in authStore
  → Attached as Authorization: Bearer on every API request
  → SecurityConfig validates JWT (issuer-uri, jwk-set-uri)
  → cognito:groups claim → ROLE_ prefixed Spring authorities
```

---

## Pipeline Flow Design

The full pipeline is triggered synchronously on project creation and runs asynchronously. The status
field on `Project` is the single source of truth for pipeline position.

### Sequence Diagram

```
Frontend           ProjectController   ProjectService      GitAnalyzerService    AIAssessmentService
   │                      │                  │                    │                      │
   │  POST /api/v1/projects│                  │                    │                      │
   │─────────────────────►│                  │                    │                      │
   │                      │ createProject()  │                    │                      │
   │                      │─────────────────►│                    │                      │
   │                      │                  │ save(CREATED)      │                      │
   │                      │                  │ afterCommit():     │                      │
   │                      │                  │ analyzeRepoAsync() │                      │
   │                      │                  │───────────────────►│ [ASYNC]              │
   │  HTTP 201 {id, status:CREATED}          │                    │                      │
   │◄─────────────────────│                  │                    │                      │
   │                      │                  │                    │ setStatus(CLONING) ◄─┤ GAP: missing
   │                      │                  │                    │ cloneRepository()    │
   │                      │                  │                    │ setStatus(ANALYZING) │
   │                      │                  │                    │ analyzeRepository()  │
   │                      │                  │                    │ save(AnalysisResult) │
   │                      │                  │                    │ setStatus(ANALYZED)  │
   │                      │                  │                    │ deleteWorkspace()    │
   │                      │                  │                    │                      │
   │  GET /projects/{id}/status (polling)    │                    │                      │
   │─────────────────────────────────────────────────────────────►│ [GAP: endpoint missing]
   │  {status: "ANALYZED"}                   │                    │                      │
   │◄─────────────────────────────────────────────────────────────│                      │
   │                      │                  │                    │                      │
   │  POST /projects/{id}/assessment/generate│                    │                      │
   │─────────────────────►│                  │                    │                      │
   │  HTTP 202 Accepted   │ generateAssessmentAsync(projectId)───────────────────────────►
   │◄─────────────────────│                  │                    │  setStatus(ASSESSING)│
   │                      │                  │                    │  invokeBedrock() or  │
   │                      │                  │                    │  mockFixture()       │
   │                      │                  │                    │  save(Assessment)    │
   │                      │                  │                    │  setStatus(ASSESSED) │
   │                      │                  │                    │                      │
   │  GET /projects/{id}/assessment (polling)│                    │                      │
   │─────────────────────────────────────────────────────────────────────────────────────►
   │  {assessment: {...}} │                  │                    │                      │
   │◄─────────────────────────────────────────────────────────────────────────────────────
   │                      │                  │                    │                      │
   │  GET /projects/{id}/reports/cost-estimation?environment=prod │                      │
   │─────────────────────►│                  │  CostEstimationService.estimateCosts()    │
   │  {projectedMonthlyCost, savings, ...}   │                    │                      │
   │◄─────────────────────│                  │                    │                      │
   │                      │                  │                    │                      │
   │  GET /projects/{id}/infrastructure/terraform?environment=prod│                      │
   │─────────────────────►│                  │  TerraformService.generateTerraform()     │
   │  {main.tf, variables.tf, ...}           │                    │                      │
   │◄─────────────────────│                  │                    │                      │
   │                      │                  │                    │                      │
   │  GET /projects/{id}/reports/migration-guide                  │                      │
   │─────────────────────►│                  │  CostEstimationService.generateMigrationGuide()
   │  {steps:[1..7], ...} │                  │                    │                      │
   │◄─────────────────────│                  │                    │                      │
```

### Status Transition State Machine

```
CREATED ──► CLONING ──► ANALYZING ──► ANALYZED ──► ASSESSING ──► ASSESSED
   │            │            │             │             │            │
   └────────────┴────────────┴─────────────┴─────────────┴────────────┴──► FAILED
```

Status transitions are forward-only; a project in `FAILED` cannot self-recover. A re-trigger of
`analyzeRepositoryAsync` would restart from CLONING (the `analyzeRepositoryAsync` method must be
enhanced to set CLONING first, as described in Key Gaps below).

---

## Backend Component Design

### ProjectService (`com.modernize.platform.service.ProjectService`)

**Current state**: `createProject()` saves the project with status `CREATED`, registers a
`TransactionSynchronization.afterCommit()` hook that calls
`gitAnalyzerService.analyzeRepositoryAsync(saved.getId())`, and returns the `ProjectResponse`.
This wiring **already exists** — the hook fires `analyzeRepositoryAsync` after the transaction
commits, satisfying Requirement 1.9.

**Gap 1 — Missing `getProjectStatus()` method**: No method exists to return the current
`ProjectStatus` plus a human-readable `lastActivity` string. A new method must be added:

```java
// ProjectService.java — new method needed
@Transactional(readOnly = true)
public Map<String, Object> getProjectStatus(UUID id) {
    Project project = projectRepository.findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Project", id));
    return Map.of(
        "projectId", id,
        "status", project.getStatus(),
        "lastActivity", resolveLastActivity(project.getStatus()),
        "updatedAt", project.getUpdatedAt()
    );
}
```

**Gap 2 — `deleteProject` cascade**: The `projectRepository.deleteById(id)` call already triggers
the `ON DELETE CASCADE` constraints in the DB schema, so `AnalysisResult`, `Assessment`,
`Recommendation`, and `Deployment` rows are deleted. However `Report` rows (V4 migration) are also
FK-referenced to `project_id` with `ON DELETE CASCADE` — confirmed in `V4__create_report_tables.sql`.
No change needed; cascade is handled by DB.

---

### GitAnalyzerService (`com.modernize.platform.service.GitAnalyzerService`)

**Current state**: `analyzeRepositoryAsync(UUID)` is annotated `@Async`. On entry it sets status to
`ANALYZING`, then calls `cloneRepository()`, then `analyzeRepository()`, then sets `ANALYZED`, then
deletes the workspace.

**Gap 3 — Missing `CLONING` status transition**: The method jumps directly to `ANALYZING` without
first setting `CLONING`. Requirement 2.1 mandates `CLONING` before the clone operation starts. The
fix is to insert `project.setStatus(CLONING); projectRepository.save(project);` before the
`cloneRepository()` call, then set `ANALYZING` after a successful clone.

The fixed flow should be:

```
// In analyzeRepositoryAsync(), currently:
project.setStatus(Project.ProjectStatus.ANALYZING);  // ← must be split into two steps

// Required:
project.setStatus(Project.ProjectStatus.CLONING);
projectRepository.save(project);
Path repoPath = cloneRepository(project);            // ← clone happens here

project.setStatus(Project.ProjectStatus.ANALYZING);
projectRepository.save(project);
AnalysisResult result = analyzeRepository(project, repoPath);
```

**Gap 4 — Clone exception handling**: `GitAPIException` thrown inside `cloneRepository()` is
caught by the outer `catch (Exception e)` block which sets status `FAILED` — this is correct. No
structural change needed; just ensure the CLONING→FAILED path is explicit in logging.

**Existing correct behaviour**: File traversal skips `.git`, `target`, `build`, `node_modules`,
`dist`, `vendor`, and hidden dirs. Binary extensions are excluded. `complexityScore` uses
`Math.min(10.0, ...)`. Workspace is deleted after analysis (success or failure) because deletion
happens in the `finally`-equivalent outer `catch`. However, the workspace deletion in the happy
path happens only _after_ the status is set to `ANALYZED` — workspace is not cleaned up in the
`FAILED` path. The fix is to move `deleteDirectory(repoPath)` into a `finally` block wrapping the
analysis section so it always runs.

---

### AIAssessmentService (`com.modernize.platform.service.AIAssessmentService`)

**Current state**: `generateAssessmentAsync(UUID)` is `@Async @Transactional`. It sets `ASSESSING`,
invokes Bedrock or returns mock fixture, persists `Assessment` + `Recommendations`, sets `ASSESSED`.
`getLatestAssessment(UUID)` is a read-only query method.

**Gap 5 — Method name mismatch with `AIController`**: `AIController` calls
`aiAssessmentService.generateAssessmentAsync(projectId)`. The service method is indeed named
`generateAssessmentAsync` — this is **already aligned**.

**Gap 6 — No state guard (INVALID_STATE check)**: Requirement 4.9 states that if the project status
is not `ANALYZED` when POST assess is called, the platform must return HTTP 409. Currently
`generateAssessmentAsync` does not check the incoming status. The controller or service must guard:

```java
// In AIController.generateAssessment() or AIAssessmentService.generateAssessmentAsync():
if (project.getStatus() != Project.ProjectStatus.ANALYZED) {
    throw new IllegalStateException("Project must be in ANALYZED status to trigger assessment. Current: "
        + project.getStatus());
}
```

`IllegalStateException` is already mapped to HTTP 409 in `GlobalExceptionHandler`.

**Gap 7 — `generateAssessment` method**: `PipelineOrchestrationService` calls
`aiAssessmentService.generateAssessment(projectId)` (no `Async` suffix), but the service only
exposes `generateAssessmentAsync`. Either `PipelineOrchestrationService` must call the async method,
or a synchronous overload must be added. Since the pipeline already polls for status, the async
method is preferred — `PipelineOrchestrationService` should call `generateAssessmentAsync`.

---

### PipelineOrchestrationService (`com.modernize.platform.service.PipelineOrchestrationService`)

**Current state**: `runFullPipeline(UUID)` references `InfrastructureService.generateInfrastructure()`,
but `InfrastructureService` **does not exist** in the codebase. The actual class is `TerraformService`.

**Gap 8 — Phantom `InfrastructureService` dependency**: The field declaration
`private final InfrastructureService infrastructureService;` will cause a Spring context startup
failure (`NoSuchBeanDefinitionException`). This must be replaced with
`private final TerraformService terraformService;` and the call updated to
`terraformService.generateTerraform(projectId, "prod")`.

**Gap 9 — `PipelineOrchestrationService.runFullPipeline` is never called**: `ProjectService`
triggers `gitAnalyzerService.analyzeRepositoryAsync()` directly (not `runFullPipeline`). This means
the pipeline only runs clone + analysis. The AI assessment step is never automatically triggered
after analysis. To wire the full pipeline:

Option A (minimal change): In `gitAnalyzerService.analyzeRepositoryAsync()`, after setting
`ANALYZED`, call `aiAssessmentService.generateAssessmentAsync(projectId)` directly.

Option B (orchestration-first): Replace `ProjectService`'s `afterCommit()` hook to call
`pipelineOrchestrationService.runFullPipeline(projectId)` instead of `gitAnalyzerService.analyzeRepositoryAsync()`.
This requires fixing Gap 8 first and updating `PipelineOrchestrationService` to call the correct
`generateAssessmentAsync` method.

Option B is the cleaner design and aligns with the intent of `PipelineOrchestrationService`. The
`ProjectService` dependency on `GitAnalyzerService` should be replaced with a dependency on
`PipelineOrchestrationService`.

---

### CostEstimationService (`com.modernize.platform.service.CostEstimationService`)

**Current state**: `estimateCosts(UUID, String env)` computes the full breakdown. `generateMigrationGuide(UUID)`
produces the 7-step guide. Both exist and match requirements.

**Gap 10 — savings.percent can exceed 100**: If `projectedMonthlyCost > currentEstimatedCost` (e.g.,
for very small repos with `complexityScore < 1.0`), `monthlySavings` becomes negative and
`savingsPercent` becomes negative. The property that `savings.percent < 100` should always hold
because `projectedTotal > 0`; however a negative savings percentage should be surfaced honestly
rather than clamped. The rounding to 2 decimal places is already implemented via `round()`.

---

### TerraformService (`com.modernize.platform.service.TerraformService`)

**Current state**: `generateTerraform(UUID, String env)` returns a `Map<String,String>` with the
four Terraform files. All four file generators are implemented.

**Gap 11 — Wrong URL path in `InfrastructureController`**: The controller maps
`POST /api/v1/projects/{projectId}/infrastructure/generate` and
`GET /api/v1/projects/{projectId}/infrastructure/preview`. Requirement 7.1 specifies
`GET /api/v1/projects/{projectId}/infrastructure/terraform?environment=`. The path `preview` should
be renamed to `terraform` (or aliased) to match the spec. The `generate` endpoint could remain as
an alias but the primary path referenced by the requirements is `/terraform`.

---

### ReportController (`com.modernize.platform.controller.ReportController`)

**Gap 12 — Silent exception swallow in `getSummaryReport`**: The `try/catch` block around
`aiAssessmentService.getLatestAssessment()` silently suppresses exceptions and leaves the
`assessment` key absent from the response. Requirement 6.1 says the assessment should be returned
"if available" — this is acceptable, but the catch should be narrowed to
`ResourceNotFoundException` only, not bare `Exception`, to avoid hiding unexpected errors.

**Gap 13 — No 404 when AnalysisResult is missing**: Requirement 6.5 states that if the project has
no `AnalysisResult`, the platform must return HTTP 404. Currently, if
`analysisResultRepository.findFirstByProjectIdOrderByCreatedAtDesc` returns empty, the `analysis`
key is simply absent (since it uses `ifPresent`). The method must check and return 404 explicitly:

```java
AnalysisResult ar = analysisResultRepository
    .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
    .orElseThrow(() -> new ResourceNotFoundException("AnalysisResult for project", projectId));
report.put("analysis", AnalysisResponse.fromEntity(ar));
```

---

## API Design

All endpoints are under base path `/api/v1`. JWT (`Authorization: Bearer <token>`) is required on
all `/api/v1/**` endpoints except `/actuator/health`. The `dev` Spring profile with
`app.security.permit-all=true` bypasses auth for local development.

| Method | Path | Request Body / Params | Success Response | Auth | Notes |
|--------|------|-----------------------|-----------------|------|-------|
| POST | `/api/v1/projects` | `{name, repositoryUrl, branch?, sourceTechnology?, description?}` | 201 `ProjectResponse` | JWT | Creates project + triggers pipeline |
| GET | `/api/v1/projects` | — | 200 `List<ProjectResponse>` | JWT | All projects |
| GET | `/api/v1/projects/{id}` | — | 200 `ProjectResponse` | JWT | 404 if not found |
| PUT | `/api/v1/projects/{id}` | `{name?, description?}` | 200 `ProjectResponse` | JWT | |
| DELETE | `/api/v1/projects/{id}` | — | 204 No Content | JWT | Cascades to all child entities |
| **GET** | **`/api/v1/projects/{id}/status`** | — | 200 `{projectId, status, lastActivity, updatedAt}` | JWT | **Gap: endpoint does not exist** |
| GET | `/api/v1/projects/{projectId}/analysis` | — | 200 `List<AnalysisResponse>` | JWT | All analysis results for project |
| GET | `/api/v1/projects/{projectId}/analysis/latest` | — | 200 `AnalysisResponse` | JWT | 404 if none |
| POST | `/api/v1/projects/{projectId}/analysis/trigger` | — | 202 Accepted | JWT | Re-triggers analysis |
| POST | `/api/v1/projects/{projectId}/assessment/generate` | — | 202 Accepted | JWT | Triggers async Bedrock assessment; 409 if status ≠ ANALYZED |
| GET | `/api/v1/projects/{projectId}/assessment` | — | 200 `AssessmentResponse` | JWT | 404 if none |
| GET | `/api/v1/projects/{projectId}/reports/summary` | — | 200 `{project, analysis, assessment?, generatedAt}` | JWT | 404 if no AnalysisResult |
| GET | `/api/v1/projects/{projectId}/reports/cost-estimation` | `?environment=dev\|staging\|prod` | 200 cost breakdown | JWT | 404 if no Assessment |
| GET | `/api/v1/projects/{projectId}/reports/migration-guide` | — | 200 `MigrationGuide` | JWT | 404 if no Assessment |
| **GET** | **`/api/v1/projects/{projectId}/infrastructure/terraform`** | `?environment=dev\|staging\|prod` | 200 `{main.tf, variables.tf, outputs.tf, terraform.tfvars}` | JWT | **Gap: path is currently `/preview`** |
| POST | `/api/v1/projects/{projectId}/infrastructure/generate` | `?environment=dev\|staging\|prod` | 200 `TerraformBundle` | JWT | Alias for terraform generation |
| GET | `/actuator/health` | — | 200 `{status:UP}` | None | Health check for ALB |
| GET | `/swagger-ui/**` | — | Swagger UI | None (non-prod profiles only) | |

### Standard Error Envelope

All error responses use the format (from `GlobalExceptionHandler`):

```json
{
  "timestamp": "2025-01-01T12:00:00",
  "status": 409,
  "error": "Conflict",
  "message": "Project must be in ANALYZED status to trigger assessment. Current: CREATED"
}
```

Requirement 10.3 calls for `{"success": false, "error": {"code": "...", "message": "..."}, "timestamp": "..."}`.
The current `GlobalExceptionHandler` does not produce this exact shape (it uses a flat map without
`success:false` and without a `code` subfield). The handler needs to be updated to conform, or the
requirement's format needs to be aligned with what's already consistent across the codebase. The
recommended approach is to add a `code` field to the error body and a `success: false` field:

```java
// GlobalExceptionHandler.buildErrorResponse() — to be updated:
body.put("success", false);
body.put("error", Map.of("code", deriveCode(status), "message", message));
body.put("timestamp", LocalDateTime.now());
```

---

## Data Models

### Entity Relationship Diagram

```
users (1) ──────────────────────────────────────────────────────────────────── (not FK'd to projects in schema)

projects
  id (UUID PK)
  name, description, repository_url, branch
  status: CREATED|CLONING|ANALYZING|ANALYZED|ASSESSING|ASSESSED|PLANNING|PLANNED|DEPLOYING|DEPLOYED|FAILED
  source_technology: JAVA_LEGACY|DOTNET_FRAMEWORK|COBOL|PHP|PYTHON_LEGACY|NODEJS_LEGACY
  owner_id (VARCHAR, Cognito sub — not a FK)
  organization_id, visibility
  created_at, updated_at
     │
     ├──(1:N CASCADE)──► analysis_results
     │    id, project_id (FK)
     │    total_files, total_lines_of_code, primary_language
     │    language_breakdown (jsonb), dependencies (jsonb)
     │    frameworks_detected (jsonb), architecture_pattern (jsonb)
     │    complexity_score (DOUBLE), database_type, has_tests
     │    api_endpoints (jsonb), created_at
     │
     ├──(1:N CASCADE)──► assessments
     │    id, project_id (FK)
     │    modernization_strategy: REHOST|REPLATFORM|REFACTOR|REARCHITECT|REBUILD|REPLACE
     │    readiness_score (DOUBLE 0–100)
     │    estimated_effort_weeks (INT > 0)
     │    risk_level: LOW|MEDIUM|HIGH|CRITICAL
     │    summary (TEXT), target_architecture (jsonb), migration_phases (jsonb)
     │    created_at
     │         │
     │         └──(1:N CASCADE)──► recommendations
     │              id, assessment_id (FK)
     │              title, description (TEXT)
     │              category: COMPUTE|DATABASE|STORAGE|NETWORKING|SECURITY|MONITORING|CICD|CONTAINERIZATION
     │              priority: HIGH|MEDIUM|LOW
     │              effort_estimate, aws_services
     │              is_automated (BOOL), sort_order, created_at
     │
     ├──(1:N CASCADE)──► deployments
     │    id, project_id (FK), status, environment
     │    terraform_plan_url, terraform_state_url
     │    resource_outputs (jsonb), ecs_cluster_arn, alb_dns_name
     │    started_at, completed_at, error_message, initiated_by
     │
     ├──(1:N CASCADE)──► reports  [V4 migration]
     │    id, project_id (FK), title, report_type, version
     │    status: QUEUED|IN_PROGRESS|COMPLETED|FAILED
     │    model_id, total_input_tokens, total_output_tokens
     │    created_at, completed_at
     │         │
     │         └──(1:N CASCADE)──► report_sections
     │              id, report_id (FK), section_key (UNIQUE per report)
     │              section_title, section_order
     │              content (TEXT, MARKDOWN format)
     │              content_format, status, created_at
     │
     └──(1:N CASCADE)──► cost_estimates  [V1 migration]
          id, project_id (FK)
          current_monthly_cost (jsonb), projected_monthly_cost (jsonb)
          annual_savings, savings_percent, break_even_months
          assumptions (jsonb), detailed_breakdown (jsonb)
```

### Key Schema Notes

- `projects.status` is a `VARCHAR(50)` with a Spring `@Enumerated(EnumType.STRING)` mapping to
  `Project.ProjectStatus`. All valid values are enforced at the application layer.
- `assessments.target_architecture` and `assessments.migration_phases` are `JSONB` columns stored
  via Hibernate's `@JdbcTypeCode(SqlTypes.JSON)`.
- `analysis_results.language_breakdown` stores `Map<String, Long>` serialized as JSONB.
- `report_sections` has a `UNIQUE (report_id, section_key)` constraint to prevent duplicate sections.
- `cost_estimates` table exists in the schema but `CostEstimationService` returns data on-the-fly
  without persisting to `cost_estimates`. Requirement 5 does not mandate persistence; it is a
  read-only computation. The table is available for future use.
- Flyway migration files: `V1`, `V4`, `V7` (adds `owner_id` to projects). No `V2`, `V3`, `V5`, `V6`
  exist; `baseline-on-migrate: true` in application.yml handles this gap.

---

## Frontend Design

### Page Structure

Each page maps to a React route and consumes the backend REST API.

```
App (AuthProvider wrapping all routes)
├── / (Dashboard)
│   ├── ProjectStatusBadge — polls GET /projects/{id}/status every 5s while status is CLONING|ANALYZING|ASSESSING
│   ├── ProjectList — GET /api/v1/projects
│   └── CreateProjectForm — POST /api/v1/projects
│
├── /repository-analysis (AnalysisPage)
│   ├── AnalysisSummary — GET /api/v1/projects/{id}/analysis/latest
│   └── LanguageBreakdownChart
│
├── /ai-assessment (AssessmentPage)
│   ├── AssessmentTriggerButton — POST /api/v1/projects/{id}/assessment/generate
│   ├── AssessmentStatusPoller — GET /api/v1/projects/{id}/status (polls until ASSESSED or FAILED)
│   └── AssessmentResultPanel — GET /api/v1/projects/{id}/assessment
│
├── /cost-estimation (CostPage)
│   ├── EnvironmentSelector (dev|staging|prod)
│   └── CostBreakdownTable — GET /api/v1/projects/{id}/reports/cost-estimation?environment=X
│
├── /reports (ReportsPage)
│   └── SummaryReport — GET /api/v1/projects/{id}/reports/summary
│
├── /infrastructure (InfrastructurePage)
│   ├── EnvironmentSelector
│   └── TerraformFileViewer — GET /api/v1/projects/{id}/infrastructure/terraform?environment=X
│
└── /deployment (DeploymentPage)
    └── MigrationGuideViewer — GET /api/v1/projects/{id}/reports/migration-guide
```

### API Integration Pattern

All API calls follow a consistent pattern using the `authStore` for JWT:

```typescript
// Pattern: every API call attaches the stored JWT
const headers = {
  'Authorization': `Bearer ${authStore.getToken()}`,
  'Content-Type': 'application/json'
};

// Error handling: parse error.message from the response envelope
if (!response.ok) {
  const err = await response.json();
  throw new Error(err.message ?? err.error ?? 'Unknown error');
}
```

### Status Polling

The frontend polls `GET /api/v1/projects/{id}/status` (Gap: this endpoint must be added to
`ProjectController`) every 5 seconds while status is in a non-terminal state
(`CLONING`, `ANALYZING`, `ASSESSING`, `PLANNING`, `DEPLOYING`). Terminal states are
`ANALYZED`, `ASSESSED`, `PLANNED`, `DEPLOYED`, `FAILED`.

```typescript
// Polling pseudocode
const TERMINAL = new Set(['ANALYZED','ASSESSED','PLANNED','DEPLOYED','FAILED','CREATED']);
let interval = setInterval(async () => {
  const { status } = await api.getProjectStatus(projectId);
  setStatus(status);
  if (TERMINAL.has(status)) clearInterval(interval);
}, 5000);
```

### CloudFront SPA Routing

CloudFront must be configured with a custom error response: HTTP 403/404 → return `index.html` with
HTTP 200. This allows React Router to handle all client-side routes without CloudFront returning 404.

---

## Security Design

### JWT Authentication Flow

```
1. User logs in via Amazon Cognito User Pool (Hosted UI or SDK)
2. Cognito issues JWT with:
   - iss: https://cognito-idp.{region}.amazonaws.com/{userPoolId}
   - sub: user's Cognito sub (used as ownerId)
   - cognito:groups: ["admin", "user", ...]  ← mapped to ROLE_ADMIN, ROLE_USER
3. Frontend stores JWT in authStore (in-memory or secure storage)
4. Every API request: Authorization: Bearer <JWT>
5. Spring Security (SecurityConfig):
   - Validates JWT signature against Cognito JWKS endpoint
   - Validates exp, iss claims
   - Extracts cognito:groups → prefixes with ROLE_ → populates SecurityContext
6. Method-level security (@PreAuthorize) is enabled via @EnableMethodSecurity
```

### SecurityConfig Profiles

| Profile | Behaviour |
|---------|-----------|
| `!dev` (prod/staging) | Full JWT validation via `oauth2ResourceServer.jwt`. `/actuator/health`, `/swagger-ui/**`, `/v3/api-docs/**`, `/api/v1/auth/**` are permit-all. Admin endpoints require `ROLE_ADMIN`. All other endpoints require authentication. |
| `dev` with `permit-all=false` | Same JWT validation, but `/actuator/**` also permit-all. |
| `dev` with `permit-all=true` | All requests permitted (local development without Cognito). |

### CORS Configuration

`CorsConfig` reads `app.cors.allowed-origins` from application properties. In production this must
be set to the CloudFront distribution URL (e.g., `https://d1234abcd.cloudfront.net`) to restrict
cross-origin access. In `application-dev.yml` it defaults to `http://localhost:5173,http://localhost:3000`.

The CORS config registers `CorsConfigurationSource` as a bean and the `SecurityFilterChain` calls
`.cors(cors -> cors.configure(http))` which picks up this bean automatically.

### API Security Matrix

| Endpoint | Auth Required | Role | Notes |
|----------|---------------|------|-------|
| `GET /actuator/health` | No | — | ALB health checks |
| `GET /swagger-ui/**` | No (non-prod) | — | Dev/staging only |
| `GET /api/v1/auth/**` | No | — | Cognito callback placeholder |
| `POST /api/v1/projects` | Yes | authenticated | |
| All other `/api/v1/**` | Yes | authenticated | |
| `/api/v1/admin/**` | Yes | `ROLE_ADMIN` | |

---

## Components and Interfaces

### Key Service Interfaces (Spring Beans)

```java
// ProjectService — project lifecycle
ProjectResponse createProject(ProjectRequest request);
ProjectResponse getProject(UUID id);
List<ProjectResponse> getAllProjects();
ProjectResponse updateProject(UUID id, ProjectRequest request);
void deleteProject(UUID id);
Map<String, Object> getProjectStatus(UUID id);  // NEW — to be added

// GitAnalyzerService — clone + analysis
void analyzeRepositoryAsync(UUID projectId);  // @Async

// AIAssessmentService — Bedrock assessment
void generateAssessmentAsync(UUID projectId);  // @Async @Transactional
AssessmentResponse getLatestAssessment(UUID projectId);

// CostEstimationService — cost + migration guide
Map<String, Object> estimateCosts(UUID projectId, String environment);
Map<String, Object> generateMigrationGuide(UUID projectId);

// TerraformService — IaC generation
Map<String, String> generateTerraform(UUID projectId, String environment);

// PipelineOrchestrationService — full pipeline coordination
void runFullPipeline(UUID projectId);  // @Async
```

### DTO Summary

| DTO | Fields |
|-----|--------|
| `ProjectRequest` | name (NotBlank), repositoryUrl (NotBlank, URL pattern), branch?, sourceTechnology?, description? |
| `ProjectResponse` | id, name, repositoryUrl, branch, status, sourceTechnology, createdAt, updatedAt |
| `AnalysisResponse` | (fromEntity) all AnalysisResult fields |
| `AssessmentResponse` | (fromEntity) all Assessment fields + recommendations list |

---

## Key Gaps to Address

A consolidated list of all defects and missing pieces identified from codebase review, ordered by
severity:

### Gap 1 — `PipelineOrchestrationService` references non-existent `InfrastructureService`
**File**: `PipelineOrchestrationService.java`
**Problem**: `private final InfrastructureService infrastructureService;` will cause Spring context
startup failure (`NoSuchBeanDefinitionException`). No class named `InfrastructureService` exists.
**Fix**: Replace with `private final TerraformService terraformService;` and update the call to
`terraformService.generateTerraform(projectId, "prod")`.

### Gap 2 — Missing `CLONING` status transition in `GitAnalyzerService`
**File**: `GitAnalyzerService.java`, method `analyzeRepositoryAsync`
**Problem**: Status jumps from `CREATED` to `ANALYZING` without setting `CLONING` first.
Requirement 2.1 mandates `CLONING` before the clone operation.
**Fix**: Before calling `cloneRepository()`, set and save status to `CLONING`.

### Gap 3 — Missing `GET /api/v1/projects/{id}/status` endpoint
**File**: `ProjectController.java`
**Problem**: No endpoint exists for polling project status. The frontend has no way to poll for
pipeline progress without fetching the full project object.
**Fix**: Add `@GetMapping("/{id}/status")` to `ProjectController` delegating to
`projectService.getProjectStatus(id)`. Add `getProjectStatus()` to `ProjectService` (returns
`{projectId, status, lastActivity, updatedAt}`).

### Gap 4 — `PipelineOrchestrationService.runFullPipeline` is never invoked
**File**: `ProjectService.java`
**Problem**: `afterCommit()` calls `gitAnalyzerService.analyzeRepositoryAsync()` directly, bypassing
`PipelineOrchestrationService`. The AI assessment step is never automatically triggered.
**Fix**: Change `ProjectService` to depend on `PipelineOrchestrationService` and call
`pipelineOrchestrationService.runFullPipeline(saved.getId())` in `afterCommit()`. This also fixes
Gap 1 transitively (after Gap 1 is resolved first).

### Gap 5 — No HTTP 409 guard when triggering assessment on wrong status
**File**: `AIController.java` or `AIAssessmentService.java`
**Problem**: Requirement 4.9 requires HTTP 409 when `POST /assess` is called on a project not in
`ANALYZED` status. No guard exists.
**Fix**: Add a status check in `generateAssessmentAsync` before setting `ASSESSING`:
```java
if (project.getStatus() != Project.ProjectStatus.ANALYZED) {
    throw new IllegalStateException("Project must be in ANALYZED status. Current: " + project.getStatus());
}
```

### Gap 6 — `ReportController.getSummaryReport` swallows all exceptions silently
**File**: `ReportController.java`, method `getSummaryReport`
**Problem**: `catch (Exception e)` on the assessment lookup silently suppresses all exceptions
including unexpected ones. Requirement 6.5 also requires HTTP 404 when no `AnalysisResult` exists,
but the current code returns 200 with the `analysis` key absent.
**Fix**:
1. Replace `ifPresent` with `orElseThrow(() -> new ResourceNotFoundException(...))` for analysis.
2. Narrow the assessment catch to `ResourceNotFoundException` only.

### Gap 7 — `InfrastructureController` path mismatch (`/preview` vs `/terraform`)
**File**: `InfrastructureController.java`
**Problem**: Requirement 7.1 specifies `GET /api/v1/projects/{id}/infrastructure/terraform`.
The controller exposes `GET .../infrastructure/preview` and `POST .../infrastructure/generate`.
**Fix**: Add or rename the GET mapping to `@GetMapping("/terraform")`. The `generate` POST endpoint
can remain as is.

### Gap 8 — Workspace not cleaned up in FAILED path
**File**: `GitAnalyzerService.java`, method `analyzeRepositoryAsync`
**Problem**: `deleteDirectory(repoPath)` is only called after successful analysis. If an exception
occurs after the workspace is created (but before analysis completes), the workspace is left on disk.
**Fix**: Wrap the analysis section in try/finally so `deleteDirectory` always runs if `repoPath`
was created.

### Gap 9 — `AIController` path inconsistency with requirements
**File**: `AIController.java`
**Problem**: The controller maps to `POST /api/v1/projects/{projectId}/assessment/generate` but
Requirement 4.1 specifies `POST /api/v1/projects/{id}/assess`. Also, Requirement 4.8 specifies
`GET /api/v1/projects/{id}/assessment` which is already mapped in `AIController`.
**Fix**: Keep the existing `generate` path but add a path alias `/assess` via `@PostMapping` on
`AIController` or a separate mapping to satisfy the requirement path exactly.

### Gap 10 — Error response format does not match Requirement 10.3
**File**: `GlobalExceptionHandler.java`
**Problem**: Current error shape is `{timestamp, status, error, message}`. Requirement 10.3 calls
for `{success:false, error:{code, message}, timestamp}`.
**Fix**: Update `buildErrorResponse()` to produce the structured envelope. Define `deriveCode()`
to map HTTP status to error codes (`NOT_FOUND → RESOURCE_NOT_FOUND`, `BAD_REQUEST → VALIDATION_ERROR`,
`CONFLICT → INVALID_STATE`, `500 → INTERNAL_ERROR`).

---

## Error Handling

### Exception Hierarchy

```
RuntimeException
├── ResourceNotFoundException  → HTTP 404 (RESOURCE_NOT_FOUND)
└── IllegalStateException       → HTTP 409 (INVALID_STATE)
    (Spring validation)         → HTTP 400 (VALIDATION_ERROR)  [MethodArgumentNotValidException]
    (unhandled)                 → HTTP 500 (INTERNAL_ERROR)
```

### Async Phase Error Handling

Each `@Async` method (`analyzeRepositoryAsync`, `generateAssessmentAsync`) must:
1. Catch all exceptions in the outermost try/catch
2. Set `project.status = FAILED`
3. Log `ERROR` with project UUID and full stack trace
4. Not propagate the exception (async callers cannot receive exceptions)

```
analyzeRepositoryAsync(UUID):
  try:
    set CLONING, clone, set ANALYZING, analyze, save AnalysisResult, set ANALYZED
    deleteWorkspace() (always, via finally)
    trigger generateAssessmentAsync(projectId) after ANALYZED
  catch Exception:
    log.error("...", projectId, e)
    set FAILED
    deleteWorkspace() (always, via finally)

generateAssessmentAsync(UUID):
  try:
    guard: status must be ANALYZED → throw IllegalStateException if not
    set ASSESSING
    invoke Bedrock or mock
    save Assessment + Recommendations
    set ASSESSED
  catch Exception:
    log.error("...", projectId, e)
    set FAILED
```

### Validation

`ProjectRequest` uses Bean Validation:
- `name`: `@NotBlank`
- `repositoryUrl`: `@NotBlank` + `@Pattern(regexp = "^(https?|git)://.*\\.git$|^git@.*:.*\\.git$")`

`sourceTechnology` enum parsing happens inside `ProjectService.createProject()` using
`Project.SourceTechnology.valueOf(...)`. An invalid value throws `IllegalArgumentException`, which
should be caught and re-thrown as a validation error (currently unhandled — will produce HTTP 500).
Fix: add an `@ExceptionHandler(IllegalArgumentException.class)` in `GlobalExceptionHandler` mapping
to HTTP 400.

---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a
system — essentially, a formal statement about what the system should do. Properties serve as the
bridge between human-readable specifications and machine-verifiable correctness guarantees.*

---

### Property 1: Valid project creation always returns an ID with CREATED status

*For any* valid `(name, repositoryUrl)` pair (where repositoryUrl matches the Git URL pattern),
`POST /api/v1/projects` must return HTTP 201 and the persisted project must have `status = CREATED`.

**Validates: Requirements 1.1**

---

### Property 2: Invalid repository URLs are always rejected

*For any* string that does not match the pattern `^(https?|git)://.*\\.git$|^git@.*:.*\\.git$`,
submitting it as `repositoryUrl` in a project creation request must return HTTP 400.

**Validates: Requirements 1.2**

---

### Property 3: Missing branch defaults to "main"

*For any* project creation request that omits the `branch` field, the persisted project must have
`branch = "main"`.

**Validates: Requirements 1.4**

---

### Property 4: Status endpoint always returns a valid status and lastActivity

*For any* project UUID that exists in the system, `GET /api/v1/projects/{id}/status` must return
HTTP 200 with both a non-null `status` field (one of the `ProjectStatus` enum values) and a
non-null `lastActivity` string.

**Validates: Requirements 1.10**

---

### Property 5: Status transitions are strictly forward through the pipeline

*For any* project that reaches status `S` during the pipeline, it must have previously passed
through all statuses earlier in the sequence `CREATED → CLONING → ANALYZING → ANALYZED → ASSESSING
→ ASSESSED`. No status in the sequence may be skipped in the forward direction (except on the FAILED
path, which can be reached from any non-terminal state).

**Validates: Requirements 2.1, 2.6, 4.1, 4.6**

---

### Property 6: Clone failure always sets status to FAILED

*For any* project where `cloneRepository()` throws a `GitAPIException` (simulated via mocking),
the project status must end up as `FAILED` and must never be `ANALYZING`, `ANALYZED`, or any
later state.

**Validates: Requirements 2.4**

---

### Property 7: Workspace is always deleted after analysis, regardless of outcome

*For any* project that has been through `analyzeRepositoryAsync()` (whether successful or failed),
the workspace directory at `{workspaceBasePath}/{projectId}` must not exist on the filesystem after
the method completes.

**Validates: Requirements 2.7**

---

### Property 8: Excluded directories do not contribute to analysis metrics

*For any* repository containing files under `.git/`, `target/`, `build/`, `node_modules/`,
`dist/`, `vendor/`, or any hidden directory (name starting with `.`), those files must not appear
in `totalFiles`, `totalLinesOfCode`, or `languageBreakdown` in the resulting `AnalysisResult`.

**Validates: Requirements 3.1**

---

### Property 9: complexityScore is always in the range [1.0, 10.0]

*For any* non-negative combination of `(totalLines, fileCount, methodCount, classCount)` passed to
`calculateComplexity()`, the returned value must satisfy `1.0 <= result <= 10.0`.

**Validates: Requirements 3.7**

---

### Property 10: primaryLanguage is always the code-class language with the most lines

*For any* `languageBreakdown` map, the `primaryLanguage` field in the `AnalysisResult` must equal
the key with the highest line count among the set
`{Java, Python, C#, TypeScript, JavaScript, Kotlin, Go, Rust, Ruby, PHP, Shell, Terraform}`.
If no code-class language is present, any non-empty fallback is acceptable.

**Validates: Requirements 3.4**

---

### Property 11: Assessment with status ≠ ANALYZED is rejected with HTTP 409

*For any* project in a status other than `ANALYZED` (i.e., in
`CREATED`, `CLONING`, `ANALYZING`, `ASSESSING`, `ASSESSED`, `PLANNED`, `DEPLOYING`, `DEPLOYED`, `FAILED`),
`POST /api/v1/projects/{id}/assessment/generate` must return HTTP 409.

**Validates: Requirements 4.9**

---

### Property 12: Mock assessment always returns the exact fixture values

*For any* project with `bedrock.mock-enabled=true`, `generateAssessmentAsync()` must produce an
`Assessment` with exactly `modernizationStrategy = REFACTOR`, `readinessScore = 72.5`,
`estimatedEffortWeeks = 12`, `riskLevel = MEDIUM`, and at least 5 `Recommendation` records covering
categories `CONTAINERIZATION`, `DATABASE`, `NETWORKING`, `CICD`, and `MONITORING`.

**Validates: Requirements 4.5**

---

### Property 13: Cost estimation monetary values are always rounded to 2 decimal places

*For any* `(projectId, environment)` input to `estimateCosts()`, every numeric monetary field in
the response (`projectedMonthlyCost.*`, `currentEstimatedCost.*`, `savings.monthly`, `savings.annual`)
must satisfy `Math.round(v * 100) / 100.0 == v`.

**Validates: Requirements 5.10**

---

### Property 14: savings.percent < 100 for all valid cost estimates

*For any* cost estimate where `projectedMonthlyCost.total > 0`, the `savings.percent` value must
be less than 100 (since the projected cost is always greater than zero, you can never save 100% or
more). Additionally, `savings.percent` must equal
`(currentEstimatedCost.total - projectedMonthlyCost.total) / currentEstimatedCost.total * 100`
rounded to 2 decimal places.

**Validates: Requirements 5.6**

---

### Property 15: ECS and RDS tiers match environment spec exactly

*For any* call to `estimateCosts(projectId, "dev")`, the ECS task count is 1 and the key used for
pricing is `512_1024`. For `"staging"`, task count is 2 and key is `1024_2048`. For `"prod"`, task
count is 3 and key is `2048_4096` and `multiAZ = true`. These must never be swapped.

**Validates: Requirements 5.2, 5.3**

---

### Property 16: Terraform bundle always contains exactly the four required files

*For any* project with an existing `Assessment`, `generateTerraform(projectId, env)` must return
a map containing exactly the keys `main.tf`, `variables.tf`, `outputs.tf`, and `terraform.tfvars`,
each mapping to a non-empty string.

**Validates: Requirements 7.1**

---

### Property 17: Project name slug is idempotent

*For any* project name string `n`, the slug transformation
`n.toLowerCase().replaceAll("[^a-z0-9]", "-")` applied twice must equal the result of applying it
once (i.e., the transformation is idempotent). The slug must contain only `[a-z0-9-]`.

**Validates: Requirements 7.8**

---

### Property 18: Migration guide always contains exactly 7 steps numbered 1 through 7

*For any* project with an existing `Assessment` and `AnalysisResult`, `generateMigrationGuide()`
must return a guide where `steps` is a list of length 7 and `steps[i].step == i + 1` for all
`i in [0, 6]`.

**Validates: Requirements 8.3**

---

### Property 19: Unauthenticated requests to all /api/v1/** endpoints return HTTP 401

*For any* endpoint path matching `/api/v1/**`, a request without an `Authorization: Bearer` header
(or with an invalid/expired JWT) must return HTTP 401. This must hold for all HTTP methods.

**Validates: Requirements 9.1, 9.2**

---

## Testing Strategy

### Dual Testing Approach

The project uses **JUnit 5** with **Spring Boot Test** (`@SpringBootTest`) for integration tests
and plain unit tests. For property-based testing the recommended library is
**[jqwik](https://jqwik.net/)** (compatible with JUnit 5, no test runner change required).

**Unit tests** should cover:
- `calculateComplexity()` with concrete examples (small/medium/large repos)
- `generateMockAssessment()` fixture values (Property 12)
- `generateTerraform()` file structure checks (Property 16)
- `generateMigrationGuide()` step count (Property 18)
- `GlobalExceptionHandler` error envelope shape

**Property-based tests** (jqwik, minimum 100 iterations each) should cover Properties 1–19 above.
Each test must include a tag comment referencing the property:

```java
// Feature: modernization-platform-core-features, Property 9: complexityScore in [1.0, 10.0]
@Property(tries = 200)
void complexityScoreAlwaysInRange(
    @ForAll @LongRange(min = 0, max = 1_000_000) long totalLines,
    @ForAll @IntRange(min = 0, max = 10_000) int fileCount,
    @ForAll @IntRange(min = 0, max = 100_000) int methodCount,
    @ForAll @IntRange(min = 0, max = 5_000) int classCount) {
  double score = service.calculateComplexity(totalLines, fileCount, methodCount, classCount);
  assertThat(score).isBetween(1.0, 10.0);
}
```

**Integration tests** (Spring context, real PostgreSQL via Testcontainers) should cover:
- Full pipeline end-to-end (Gap 4) once all wiring is fixed
- Cascade delete behaviour (Requirement 1.8)
- JWT rejection (Properties 19) using `MockMvc` with/without `Authorization` header
- `bedrock.mock-enabled=true` assessment trigger (Requirement 4.5)

**PBT Library**: jqwik 1.8.x — add to `pom.xml`:
```xml
<dependency>
    <groupId>net.jqwik</groupId>
    <artifactId>jqwik</artifactId>
    <version>1.8.3</version>
    <scope>test</scope>
</dependency>
```

**Test configuration**:
- Each property test: `@Property(tries = 100)` minimum
- Tag format in comments: `// Feature: modernization-platform-core-features, Property N: <property_text>`
- Use `@Provide` methods in jqwik to generate domain-valid inputs (e.g., valid Git URLs, valid
  project names, valid environment strings)
