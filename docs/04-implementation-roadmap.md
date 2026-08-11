# Implementation Roadmap & Deployment Guide

## AI-Powered Application Modernization Platform

**Version:** 1.0  
**Last Updated:** 2026-07-23  
**Document Type:** Implementation Plan & Operations Guide

---

## Table of Contents

- [Part 1: Implementation Roadmap](#part-1-implementation-roadmap)
- [Part 2: Deployment Guide](#part-2-deployment-guide)
- [Part 3: Developer Guide](#part-3-developer-guide)
- [Part 4: User Guide](#part-4-user-guide)
- [Part 5: Reference Implementation](#part-5-reference-implementation)

---

# Part 1: Implementation Roadmap

## Overview

The platform is implemented across 7 phases over 22 weeks, progressing from foundational infrastructure through AI-powered analysis to full deployment automation.

```
Week:  1───3   4───6   7───9   10──12   13──16   17──19   20──22
       ┌─────┐ ┌─────┐ ┌─────┐ ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐
Phase: │  1  │ │  2  │ │  3  │ │  4   │ │  5   │ │  6   │ │  7   │
       │Found│ │Repo │ │ AI  │ │Infra │ │Modern│ │CI/CD │ │Polish│
       │ation│ │Anal.│ │Assmt│ │ Gen  │ │Engine│ │Report│ │ Prod │
       └─────┘ └─────┘ └─────┘ └──────┘ └──────┘ └──────┘ └──────┘
```

---

## Phase 1 — Foundation (Weeks 1–3)

### Objective
Establish the project scaffolding, authentication, persistence layer, and development environment that all subsequent phases build upon.

### 1.1 Project Setup — Monorepo Structure

```
modernization-platform/
├── backend/
│   ├── api-gateway/                 # Spring Cloud Gateway
│   ├── auth-service/                # Cognito integration
│   ├── analysis-service/            # Repository analysis
│   ├── ai-service/                  # Bedrock integration
│   ├── infra-service/               # Terraform generation
│   ├── deployment-service/          # Container orchestration
│   ├── report-service/              # PDF/report generation
│   └── common/                      # Shared DTOs, utilities
├── frontend/
│   ├── src/
│   │   ├── components/              # Reusable UI components
│   │   ├── pages/                   # Route-level pages
│   │   ├── hooks/                   # Custom React hooks
│   │   ├── services/                # API client layer
│   │   ├── store/                   # State management (Zustand)
│   │   └── types/                   # TypeScript definitions
│   ├── public/
│   └── package.json
├── infrastructure/
│   ├── terraform/                   # Platform's own IaC
│   │   ├── modules/
│   │   ├── environments/
│   │   └── backend.tf
│   ├── docker/
│   │   ├── docker-compose.yml
│   │   ├── docker-compose.dev.yml
│   │   └── Dockerfiles/
│   └── scripts/                     # Deployment scripts
├── modules/                         # Terraform module library (for generated output)
│   ├── vpc/
│   ├── ecs/
│   ├── rds/
│   ├── alb/
│   └── ...
├── reference-apps/
│   └── bookstore/                   # Reference implementation
├── docs/
├── .github/
│   └── workflows/
├── gradle/                          # Gradle wrapper & version catalogs
├── settings.gradle.kts
├── build.gradle.kts
└── README.md
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.1.1 | Initialize monorepo with Gradle multi-project build | Backend | 1 | — |
| 1.1.2 | Configure shared dependency versions (Spring Boot 3.2, Java 21) | Backend | 0.5 | 1.1.1 |
| 1.1.3 | Setup React project with Vite + TypeScript | Frontend | 1 | — |
| 1.1.4 | Configure ESLint, Prettier, Husky pre-commit hooks | Frontend | 0.5 | 1.1.3 |
| 1.1.5 | Create Docker Compose for local development | DevOps | 1 | — |
| 1.1.6 | Configure GitHub Actions CI skeleton | DevOps | 1 | 1.1.1, 1.1.3 |

### 1.2 Authentication — Cognito + Spring Security

**Architecture:**
```
┌──────────┐     ┌──────────────┐     ┌──────────────┐
│  React   │────▶│   Cognito    │────▶│   Spring     │
│  App     │◀────│  User Pool   │     │  Security    │
└──────────┘     └──────────────┘     └──────────────┘
     │                 │                      │
     │  JWT Token      │  OIDC/OAuth2         │  Token Validation
     └─────────────────┴──────────────────────┘
```

**Cognito Configuration:**
```yaml
cognito:
  user-pool:
    name: modernization-platform-users
    password-policy:
      minimum-length: 12
      require-uppercase: true
      require-numbers: true
      require-symbols: true
    mfa: OPTIONAL
    email-verification: true
  app-client:
    name: modernization-platform-web
    oauth-flows:
      - authorization-code
    callback-urls:
      - http://localhost:3000/callback
      - https://app.modernization-platform.com/callback
    scopes:
      - openid
      - email
      - profile
```

**Spring Security Configuration:**
```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    .jwtAuthenticationConverter(cognitoJwtConverter())
                )
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/health", "/api/public/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
            )
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigSource()));
        return http.build();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.2.1 | Create Cognito User Pool via Terraform | DevOps | 1 | — |
| 1.2.2 | Implement Spring Security OAuth2 Resource Server | Backend | 2 | 1.2.1 |
| 1.2.3 | Implement JWT token validation and role extraction | Backend | 1 | 1.2.2 |
| 1.2.4 | Create React auth context with Amplify Auth | Frontend | 2 | 1.2.1 |
| 1.2.5 | Implement login/signup/password-reset flows | Frontend | 2 | 1.2.4 |
| 1.2.6 | Add protected route wrapper | Frontend | 0.5 | 1.2.4 |
| 1.2.7 | Integration test: full auth round-trip | QA | 1 | 1.2.2, 1.2.5 |

### 1.3 Database Schema — PostgreSQL/RDS

**Core Schema:**
```sql
-- Tenant & User Management
CREATE TABLE tenants (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    slug            VARCHAR(100) UNIQUE NOT NULL,
    plan            VARCHAR(50) DEFAULT 'STARTER',
    settings        JSONB DEFAULT '{}',
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID REFERENCES tenants(id),
    cognito_sub     VARCHAR(255) UNIQUE NOT NULL,
    email           VARCHAR(255) NOT NULL,
    full_name       VARCHAR(255),
    role            VARCHAR(50) DEFAULT 'USER',
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Project Management
CREATE TABLE projects (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID REFERENCES tenants(id),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    repository_url  VARCHAR(500),
    repository_type VARCHAR(50),  -- GITHUB, GITLAB, BITBUCKET
    branch          VARCHAR(255) DEFAULT 'main',
    status          VARCHAR(50) DEFAULT 'CREATED',
    created_by      UUID REFERENCES users(id),
    created_at      TIMESTAMPTZ DEFAULT NOW(),
    updated_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Analysis Results
CREATE TABLE analysis_runs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID REFERENCES projects(id),
    status          VARCHAR(50) DEFAULT 'PENDING',
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    error_message   TEXT,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE analysis_results (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_run_id UUID REFERENCES analysis_runs(id),
    category        VARCHAR(100) NOT NULL,  -- STRUCTURE, DEPENDENCY, API, DATABASE, MESSAGING
    result_data     JSONB NOT NULL,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE analysis_scores (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    analysis_run_id UUID REFERENCES analysis_runs(id),
    score_type      VARCHAR(100) NOT NULL,  -- CLOUD_READINESS, CONTAINER_READINESS, SECURITY, DEVOPS
    score           DECIMAL(5,2) NOT NULL,
    details         JSONB,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- AI Recommendations
CREATE TABLE ai_assessments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID REFERENCES projects(id),
    analysis_run_id UUID REFERENCES analysis_runs(id),
    status          VARCHAR(50) DEFAULT 'PENDING',
    recommendations JSONB,
    architecture    JSONB,
    service_boundaries JSONB,
    diagrams        JSONB,
    model_id        VARCHAR(255),
    token_usage     JSONB,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Infrastructure
CREATE TABLE infrastructure_configs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID REFERENCES projects(id),
    ai_assessment_id UUID REFERENCES ai_assessments(id),
    status          VARCHAR(50) DEFAULT 'DRAFT',
    terraform_code  TEXT,
    terraform_plan  TEXT,
    variables       JSONB,
    aws_account_id  VARCHAR(20),
    aws_region      VARCHAR(30),
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE deployments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID REFERENCES projects(id),
    infra_config_id UUID REFERENCES infrastructure_configs(id),
    status          VARCHAR(50) DEFAULT 'PENDING',
    deployment_log  TEXT,
    resources_created JSONB,
    endpoints       JSONB,
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Reports
CREATE TABLE reports (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID REFERENCES projects(id),
    report_type     VARCHAR(100) NOT NULL,  -- EXECUTIVE, ARCHITECTURE, SECURITY, COST
    status          VARCHAR(50) DEFAULT 'GENERATING',
    file_path       VARCHAR(500),
    metadata        JSONB,
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_projects_tenant ON projects(tenant_id);
CREATE INDEX idx_analysis_runs_project ON analysis_runs(project_id);
CREATE INDEX idx_analysis_results_run ON analysis_results(analysis_run_id);
CREATE INDEX idx_deployments_project ON deployments(project_id);
CREATE INDEX idx_reports_project ON reports(project_id);
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.3.1 | Create RDS PostgreSQL instance via Terraform | DevOps | 1 | — |
| 1.3.2 | Implement Flyway migrations for schema | Backend | 2 | 1.3.1 |
| 1.3.3 | Create JPA entities and repositories | Backend | 2 | 1.3.2 |
| 1.3.4 | Configure connection pooling (HikariCP) | Backend | 0.5 | 1.3.1 |
| 1.3.5 | Add audit logging (Envers) | Backend | 1 | 1.3.3 |
| 1.3.6 | Setup local PostgreSQL in Docker Compose | DevOps | 0.5 | — |

### 1.4 React Frontend Skeleton

**Page Structure:**
```
/                           → Landing/Dashboard
/login                      → Authentication
/signup                     → Registration
/projects                   → Project List
/projects/new               → Create Project
/projects/:id               → Project Overview
/projects/:id/analysis      → Analysis Results
/projects/:id/assessment    → AI Recommendations
/projects/:id/infrastructure→ Terraform Config
/projects/:id/deployment    → Deployment Status
/projects/:id/reports       → Generated Reports
/settings                   → User/Tenant Settings
/admin                      → Admin Panel (multi-tenant)
```

**Component Library (Tailwind CSS + shadcn/ui):**
```typescript
// Core layout components
├── AppShell.tsx            // Main layout with sidebar
├── Sidebar.tsx             // Navigation sidebar
├── Header.tsx              // Top bar with user menu
├── PageContainer.tsx       // Content area wrapper

// Domain components
├── ProjectCard.tsx         // Project list card
├── ScoreGauge.tsx          // Radial score display
├── AnalysisTimeline.tsx    // Step progress indicator
├── CodeViewer.tsx          // Syntax-highlighted code display
├── TerraformPreview.tsx    // Terraform code viewer
├── DeploymentLog.tsx       // Real-time log streamer
├── ArchitectureDiagram.tsx // SVG/Mermaid diagram renderer
└── CostBreakdown.tsx       // Cost estimation table
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.4.1 | Setup Tailwind CSS + shadcn/ui component library | Frontend | 1 | 1.1.3 |
| 1.4.2 | Implement AppShell layout (sidebar, header, content) | Frontend | 1 | 1.4.1 |
| 1.4.3 | Create all page routes with placeholder content | Frontend | 2 | 1.4.2 |
| 1.4.4 | Implement Dashboard page with summary cards | Frontend | 2 | 1.4.3 |
| 1.4.5 | Create project list and creation flow | Frontend | 2 | 1.4.3 |
| 1.4.6 | Build reusable domain components | Frontend | 3 | 1.4.1 |
| 1.4.7 | Setup API client layer with Axios + React Query | Frontend | 1 | 1.4.3 |

### 1.5 Basic API Structure

**API Gateway Routes:**
```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: auth-service
          uri: lb://auth-service
          predicates:
            - Path=/api/auth/**
        - id: analysis-service
          uri: lb://analysis-service
          predicates:
            - Path=/api/projects/*/analysis/**
        - id: ai-service
          uri: lb://ai-service
          predicates:
            - Path=/api/projects/*/assessment/**
        - id: infra-service
          uri: lb://infra-service
          predicates:
            - Path=/api/projects/*/infrastructure/**
        - id: deployment-service
          uri: lb://deployment-service
          predicates:
            - Path=/api/projects/*/deployment/**
        - id: report-service
          uri: lb://report-service
          predicates:
            - Path=/api/projects/*/reports/**
```

**Core API Endpoints:**
```
POST   /api/projects                    Create project
GET    /api/projects                    List projects
GET    /api/projects/:id                Get project details
DELETE /api/projects/:id                Delete project

POST   /api/projects/:id/analysis       Start analysis
GET    /api/projects/:id/analysis       Get analysis status/results
GET    /api/projects/:id/analysis/scores Get scoring results

POST   /api/projects/:id/assessment     Trigger AI assessment
GET    /api/projects/:id/assessment     Get AI recommendations

POST   /api/projects/:id/infrastructure Generate Terraform
GET    /api/projects/:id/infrastructure Get Terraform config
POST   /api/projects/:id/infrastructure/plan    Run terraform plan
POST   /api/projects/:id/infrastructure/apply   Run terraform apply

POST   /api/projects/:id/deployment     Start deployment
GET    /api/projects/:id/deployment     Get deployment status
GET    /api/projects/:id/deployment/logs Stream deployment logs (SSE)

POST   /api/projects/:id/reports        Generate reports
GET    /api/projects/:id/reports        List reports
GET    /api/projects/:id/reports/:reportId/download  Download report
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.5.1 | Implement API Gateway with routing | Backend | 2 | 1.1.1 |
| 1.5.2 | Create project CRUD endpoints | Backend | 2 | 1.3.3 |
| 1.5.3 | Implement global exception handling | Backend | 1 | 1.5.1 |
| 1.5.4 | Add request validation (Bean Validation) | Backend | 0.5 | 1.5.2 |
| 1.5.5 | Setup OpenAPI/Swagger documentation | Backend | 1 | 1.5.2 |
| 1.5.6 | Implement pagination and filtering | Backend | 1 | 1.5.2 |

### 1.6 Docker Development Environment

**docker-compose.dev.yml:**
```yaml
version: '3.8'
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: modernization_platform
      POSTGRES_USER: platform_user
      POSTGRES_PASSWORD: dev_password
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./infrastructure/docker/init-db.sql:/docker-entrypoint-initdb.d/init.sql

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  localstack:
    image: localstack/localstack:latest
    environment:
      SERVICES: s3,sqs,cognito-idp,sts
      DEFAULT_REGION: us-east-1
    ports:
      - "4566:4566"

  backend:
    build:
      context: ./backend
      dockerfile: ../infrastructure/docker/Dockerfiles/backend.dev.Dockerfile
    environment:
      SPRING_PROFILES_ACTIVE: local
      DATABASE_URL: jdbc:postgresql://postgres:5432/modernization_platform
      REDIS_HOST: redis
      AWS_ENDPOINT: http://localstack:4566
    ports:
      - "8080:8080"
    volumes:
      - ./backend:/app
    depends_on:
      - postgres
      - redis
      - localstack

  frontend:
    build:
      context: ./frontend
      dockerfile: ../infrastructure/docker/Dockerfiles/frontend.dev.Dockerfile
    environment:
      VITE_API_URL: http://localhost:8080/api
    ports:
      - "3000:3000"
    volumes:
      - ./frontend/src:/app/src

volumes:
  postgres_data:
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 1.6.1 | Create dev Dockerfiles (multi-stage with hot reload) | DevOps | 1 | 1.1.1, 1.1.3 |
| 1.6.2 | Configure Docker Compose with all services | DevOps | 1 | 1.6.1 |
| 1.6.3 | Setup LocalStack for AWS service emulation | DevOps | 1 | 1.6.2 |
| 1.6.4 | Create initialization scripts and seed data | DevOps | 0.5 | 1.3.2 |
| 1.6.5 | Document local development startup | Docs | 0.5 | 1.6.2 |

### Phase 1 Deliverables
- [x] Running monorepo with CI/CD pipeline
- [x] Working authentication (login/signup/logout)
- [x] PostgreSQL schema with migrations
- [x] React app with all routes and layout
- [x] API Gateway routing to stub services
- [x] One-command local development startup (`docker compose up`)

### Phase 1 Exit Criteria
- A new developer can clone and run the full stack in < 5 minutes
- Authentication round-trip works end-to-end
- All API endpoints return appropriate stub responses
- Frontend renders all pages with navigation working

---

## Phase 2 — Repository Analysis (Weeks 4–6)

### Objective
Build the code analysis pipeline that clones repositories and extracts structural, dependency, API, database, and messaging metadata from Java applications.

### 2.1 Git Clone Service

**Supported Providers:**
| Provider | Auth Method | Webhook Support |
|----------|-------------|-----------------|
| GitHub | Personal Access Token, GitHub App | Yes |
| GitLab | Personal Access Token, Deploy Token | Yes |
| Bitbucket | App Password, OAuth | Yes |

**Clone Service Architecture:**
```java
@Service
public class GitCloneService {
    
    private final Path workspaceRoot;
    private final EncryptionService encryptionService;
    
    public CloneResult cloneRepository(CloneRequest request) {
        // 1. Decrypt credentials
        var credentials = encryptionService.decrypt(request.getEncryptedCredentials());
        
        // 2. Prepare workspace directory
        var targetDir = workspaceRoot.resolve(request.getProjectId().toString());
        
        // 3. Clone with timeout and size limits
        var git = Git.cloneRepository()
            .setURI(request.getRepositoryUrl())
            .setBranch(request.getBranch())
            .setDirectory(targetDir.toFile())
            .setCredentialsProvider(toCredentials(credentials))
            .setCloneSubmodules(false)
            .setTimeout(300)  // 5 min timeout
            .call();
        
        // 4. Validate repository size (< 500MB)
        validateRepositorySize(targetDir);
        
        // 5. Return metadata
        return CloneResult.builder()
            .localPath(targetDir)
            .commitHash(git.log().setMaxCount(1).call().iterator().next().getName())
            .fileCount(countFiles(targetDir))
            .totalSizeBytes(calculateSize(targetDir))
            .build();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 2.1.1 | Implement Git clone with JGit (GitHub/GitLab/Bitbucket) | Backend | 3 | Phase 1 |
| 2.1.2 | Add credential encryption (AWS KMS) | Backend | 1 | 2.1.1 |
| 2.1.3 | Implement repository validation (size, type detection) | Backend | 1 | 2.1.1 |
| 2.1.4 | Add workspace cleanup scheduling | Backend | 0.5 | 2.1.1 |
| 2.1.5 | Create repository connection UI (OAuth flows) | Frontend | 2 | Phase 1 |

### 2.2 Java Analyzer

**Analysis Pipeline:**
```
Repository Clone
       │
       ▼
┌──────────────────┐
│ Language Detector │─── Confirms Java/Maven/Gradle
└────────┬─────────┘
         │
    ┌────┴────┬──────────┬──────────┬──────────┐
    ▼         ▼          ▼          ▼          ▼
┌────────┐┌────────┐┌────────┐┌────────┐┌────────┐
│Package ││Depend- ││  API   ││Database││Messag- │
│Structure││ency   ││Analyzer││Analyzer││ing     │
│Analyzer ││Analyzer││        ││        ││Analyzer│
└────┬───┘└───┬────┘└───┬────┘└───┬────┘└───┬────┘
     │        │         │         │         │
     └────────┴─────────┴─────────┴─────────┘
                        │
                        ▼
              ┌──────────────────┐
              │ Analysis Results │
              │    (JSON/DB)     │
              └──────────────────┘
```

**Package Structure Analyzer:**
```java
@Component
public class PackageStructureAnalyzer implements Analyzer {
    
    public AnalysisResult analyze(Path projectRoot) {
        var packages = new HashMap<String, PackageInfo>();
        
        // Walk Java source files
        try (var stream = Files.walk(projectRoot)) {
            stream.filter(p -> p.toString().endsWith(".java"))
                  .forEach(file -> {
                      var pkg = extractPackage(file);
                      var classInfo = parseClassInfo(file);
                      packages.computeIfAbsent(pkg, PackageInfo::new)
                              .addClass(classInfo);
                  });
        }
        
        return AnalysisResult.builder()
            .category(AnalysisCategory.STRUCTURE)
            .data(Map.of(
                "packages", packages,
                "totalClasses", countClasses(packages),
                "layering", detectLayering(packages),  // MVC, Hexagonal, etc.
                "coupling", calculateCoupling(packages),
                "cohesion", calculateCohesion(packages)
            ))
            .build();
    }
}
```

**Dependency Analyzer:**
```java
@Component
public class DependencyAnalyzer implements Analyzer {
    
    public AnalysisResult analyze(Path projectRoot) {
        var buildTool = detectBuildTool(projectRoot);  // Maven or Gradle
        var dependencies = switch (buildTool) {
            case MAVEN -> parseMavenDependencies(projectRoot);
            case GRADLE -> parseGradleDependencies(projectRoot);
        };
        
        return AnalysisResult.builder()
            .category(AnalysisCategory.DEPENDENCY)
            .data(Map.of(
                "buildTool", buildTool,
                "dependencies", dependencies,
                "frameworks", detectFrameworks(dependencies),
                "vulnerabilities", checkKnownVulnerabilities(dependencies),
                "cloudSdks", detectCloudSdks(dependencies),
                "outdatedDeps", findOutdatedDependencies(dependencies)
            ))
            .build();
    }
}
```

**API Analyzer:**
```java
@Component
public class ApiAnalyzer implements Analyzer {
    
    public AnalysisResult analyze(Path projectRoot) {
        var endpoints = new ArrayList<EndpointInfo>();
        
        // Parse Spring MVC/WebFlux annotations
        findAnnotatedClasses(projectRoot, 
            "RestController", "Controller", "RequestMapping")
            .forEach(controller -> {
                endpoints.addAll(extractEndpoints(controller));
            });
        
        return AnalysisResult.builder()
            .category(AnalysisCategory.API)
            .data(Map.of(
                "endpoints", endpoints,
                "totalEndpoints", endpoints.size(),
                "httpMethods", groupByMethod(endpoints),
                "apiStyle", detectApiStyle(endpoints),  // REST, GraphQL, SOAP
                "authentication", detectAuthMechanisms(projectRoot),
                "documentation", detectApiDocs(projectRoot)  // Swagger, OpenAPI
            ))
            .build();
    }
}
```

**Database Analyzer:**
```java
@Component
public class DatabaseAnalyzer implements Analyzer {
    
    public AnalysisResult analyze(Path projectRoot) {
        var entities = findJpaEntities(projectRoot);
        var repositories = findRepositories(projectRoot);
        var queries = extractNamedQueries(projectRoot);
        var migrations = findMigrations(projectRoot);  // Flyway, Liquibase
        
        return AnalysisResult.builder()
            .category(AnalysisCategory.DATABASE)
            .data(Map.of(
                "ormType", detectOrmType(projectRoot),  // JPA, MyBatis, JDBC
                "entities", entities,
                "repositories", repositories,
                "queries", queries,
                "migrations", migrations,
                "databaseType", detectDatabaseType(projectRoot),
                "connectionPooling", detectConnectionPooling(projectRoot),
                "transactionManagement", detectTransactionPatterns(projectRoot)
            ))
            .build();
    }
}
```

**Messaging Analyzer:**
```java
@Component
public class MessagingAnalyzer implements Analyzer {
    
    public AnalysisResult analyze(Path projectRoot) {
        return AnalysisResult.builder()
            .category(AnalysisCategory.MESSAGING)
            .data(Map.of(
                "messageBrokers", detectMessageBrokers(projectRoot),
                "producers", findMessageProducers(projectRoot),
                "consumers", findMessageConsumers(projectRoot),
                "topics", extractTopicsAndQueues(projectRoot),
                "patterns", detectMessagingPatterns(projectRoot),  // Pub/Sub, P2P, Event-driven
                "serialization", detectSerializationFormat(projectRoot)
            ))
            .build();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 2.2.1 | Implement Package Structure Analyzer | Backend | 3 | 2.1.1 |
| 2.2.2 | Implement Dependency Analyzer (Maven + Gradle) | Backend | 3 | 2.1.1 |
| 2.2.3 | Implement API Analyzer (REST endpoints) | Backend | 2 | 2.1.1 |
| 2.2.4 | Implement Database Analyzer (JPA/Hibernate) | Backend | 2 | 2.1.1 |
| 2.2.5 | Implement Messaging Analyzer (Kafka, RabbitMQ, SQS) | Backend | 2 | 2.1.1 |
| 2.2.6 | Create analyzer orchestration pipeline | Backend | 1 | 2.2.1–2.2.5 |
| 2.2.7 | Add async execution with progress reporting | Backend | 1 | 2.2.6 |

### 2.3 Scoring Engine

**Score Categories:**
```java
public enum ScoreCategory {
    CLOUD_READINESS,      // How ready for cloud deployment
    CONTAINER_READINESS,  // How easy to containerize
    SECURITY,             // Security posture
    DEVOPS_MATURITY       // CI/CD and operational readiness
}
```

**Cloud Readiness Score (0-100):**
```java
@Component
public class CloudReadinessScorer implements Scorer {
    
    public Score calculate(Map<AnalysisCategory, AnalysisResult> results) {
        var score = 100.0;
        var details = new ArrayList<ScoreDetail>();
        
        // Deductions
        if (hasLocalFilesystemDependency(results)) {
            score -= 15;
            details.add(deduction("Local filesystem usage detected", -15));
        }
        if (hasHardcodedConfig(results)) {
            score -= 10;
            details.add(deduction("Hardcoded configuration values", -10));
        }
        if (!hasExternalizedConfig(results)) {
            score -= 10;
            details.add(deduction("No externalized configuration", -10));
        }
        if (hasSessionAffinity(results)) {
            score -= 12;
            details.add(deduction("Stateful session management", -12));
        }
        if (!hasHealthEndpoint(results)) {
            score -= 8;
            details.add(deduction("No health check endpoint", -8));
        }
        if (hasCloudAntiPatterns(results)) {
            score -= 15;
            details.add(deduction("Cloud anti-patterns detected", -15));
        }
        
        // Bonuses
        if (uses12FactorPatterns(results)) {
            score += 5;
            details.add(bonus("12-Factor compliance detected", +5));
        }
        if (hasCloudSdkIntegration(results)) {
            score += 5;
            details.add(bonus("Cloud SDK usage detected", +5));
        }
        
        return new Score(ScoreCategory.CLOUD_READINESS, 
                        Math.max(0, Math.min(100, score)), details);
    }
}
```

**Container Readiness Score (0-100):**
```java
@Component
public class ContainerReadinessScorer implements Scorer {
    
    public Score calculate(Map<AnalysisCategory, AnalysisResult> results) {
        var score = 100.0;
        var details = new ArrayList<ScoreDetail>();
        
        // Check factors
        if (!hasDockerfile(results)) score -= 5;
        if (hasHeavyAppServer(results)) score -= 15;  // WebLogic, WebSphere
        if (hasNativeLibraries(results)) score -= 10;
        if (exceededRecommendedSize(results)) score -= 10;
        if (!supportsGracefulShutdown(results)) score -= 8;
        if (hasMultipleProcesses(results)) score -= 12;
        if (!hasConfigurablePort(results)) score -= 5;
        if (usesEmbeddedServer(results)) score += 10;  // Bonus: embedded Tomcat
        
        return new Score(ScoreCategory.CONTAINER_READINESS,
                        Math.max(0, Math.min(100, score)), details);
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 2.3.1 | Implement Cloud Readiness scorer | Backend | 2 | 2.2.6 |
| 2.3.2 | Implement Container Readiness scorer | Backend | 2 | 2.2.6 |
| 2.3.3 | Implement Security scorer | Backend | 2 | 2.2.6 |
| 2.3.4 | Implement DevOps Maturity scorer | Backend | 2 | 2.2.6 |
| 2.3.5 | Create score aggregation and weighting logic | Backend | 1 | 2.3.1–2.3.4 |
| 2.3.6 | Store scores with detailed breakdown | Backend | 0.5 | 2.3.5 |

### 2.4 Analysis Results UI

**UI Components:**
- Score dashboard with radial gauges (4 categories)
- Detailed score breakdown with deductions/bonuses
- Package structure tree visualization
- Dependency graph (interactive)
- API endpoint inventory table
- Database entity relationship diagram
- Messaging topology diagram
- Issue list with severity and remediation suggestions

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 2.4.1 | Build score dashboard with radial gauges | Frontend | 2 | 2.3.5 |
| 2.4.2 | Create detailed score breakdown view | Frontend | 1.5 | 2.4.1 |
| 2.4.3 | Implement dependency graph visualization (D3.js) | Frontend | 3 | 2.2.2 |
| 2.4.4 | Build API endpoint inventory table | Frontend | 1 | 2.2.3 |
| 2.4.5 | Create real-time analysis progress indicator | Frontend | 1 | 2.2.7 |
| 2.4.6 | Implement package structure tree view | Frontend | 1.5 | 2.2.1 |

### Phase 2 Deliverables
- [x] Working repository clone for all 3 providers
- [x] Complete Java analysis pipeline (5 analyzers)
- [x] Scoring engine with 4 score categories
- [x] Analysis results displayed in UI with visualizations

### Phase 2 Exit Criteria
- Bookstore reference app can be cloned and fully analyzed
- All 5 analyzers produce valid results for the reference app
- Scores are calculated and match expected ranges
- UI displays all analysis data with interactive visualizations

---

## Phase 3 — AI Assessment (Weeks 7–9)

### Objective
Integrate Amazon Bedrock to provide AI-powered code analysis, microservice boundary detection, architecture recommendations, and automated diagram generation.

### 3.1 Amazon Bedrock Integration

**Service Architecture:**
```java
@Service
public class BedrockService {
    
    private final BedrockRuntimeClient bedrockClient;
    private final PromptTemplateEngine promptEngine;
    private final TokenTracker tokenTracker;
    
    public AiResponse analyze(AiRequest request) {
        var prompt = promptEngine.render(request.getTemplate(), request.getContext());
        
        var invokeRequest = InvokeModelRequest.builder()
            .modelId("anthropic.claude-3-5-sonnet-20241022-v2:0")
            .contentType("application/json")
            .body(SdkBytes.fromUtf8String(buildPayload(prompt)))
            .build();
        
        var response = bedrockClient.invokeModel(invokeRequest);
        
        // Track token usage for cost estimation
        tokenTracker.record(request.getProjectId(), response);
        
        return parseResponse(response);
    }
    
    // Streaming for long analyses
    public Flux<String> analyzeStreaming(AiRequest request) {
        var prompt = promptEngine.render(request.getTemplate(), request.getContext());
        
        return Flux.create(sink -> {
            bedrockClient.invokeModelWithResponseStream(
                InvokeModelWithResponseStreamRequest.builder()
                    .modelId("anthropic.claude-3-5-sonnet-20241022-v2:0")
                    .body(SdkBytes.fromUtf8String(buildPayload(prompt)))
                    .build(),
                ResponseStreamHandler.builder()
                    .onText(text -> sink.next(text))
                    .onComplete(() -> sink.complete())
                    .onError(sink::error)
                    .build()
            );
        });
    }
}
```

**Model Selection Strategy:**
| Use Case | Model | Rationale |
|----------|-------|-----------|
| Code analysis & recommendations | Claude 3.5 Sonnet | Best code understanding |
| Architecture diagram generation | Claude 3.5 Sonnet | Complex reasoning |
| Quick summaries | Claude 3 Haiku | Cost-effective for simple tasks |
| Cost estimation | Claude 3 Haiku | Structured data extraction |

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 3.1.1 | Setup Bedrock client with retry logic | Backend | 1 | Phase 2 |
| 3.1.2 | Implement streaming response handling | Backend | 1 | 3.1.1 |
| 3.1.3 | Add token usage tracking and cost monitoring | Backend | 1 | 3.1.1 |
| 3.1.4 | Implement rate limiting and circuit breaker | Backend | 1 | 3.1.1 |
| 3.1.5 | Create prompt template engine | Backend | 2 | 3.1.1 |

### 3.2 Prompt Engineering for Code Analysis

**Prompt Templates:**

```markdown
# Template: Code Modernization Assessment

## System Prompt
You are an expert cloud architect specializing in Java application 
modernization to AWS. Analyze the following application metadata and 
provide actionable recommendations.

## Context
Application: {{project.name}}
Repository: {{project.repositoryUrl}}
Build Tool: {{analysis.buildTool}}
Java Version: {{analysis.javaVersion}}
Spring Boot Version: {{analysis.springBootVersion}}

## Package Structure
{{analysis.packages | formatPackageTree}}

## Dependencies
{{analysis.dependencies | formatDependencyList}}

## API Endpoints
{{analysis.endpoints | formatEndpointTable}}

## Database Usage
{{analysis.database | formatDatabaseSummary}}

## Messaging
{{analysis.messaging | formatMessagingSummary}}

## Current Scores
- Cloud Readiness: {{scores.cloudReadiness}}/100
- Container Readiness: {{scores.containerReadiness}}/100
- Security: {{scores.security}}/100
- DevOps Maturity: {{scores.devops}}/100

## Instructions
Provide your analysis in the following JSON structure:
{
  "overallAssessment": "string - 2-3 sentence summary",
  "modernizationStrategy": "REHOST | REPLATFORM | REFACTOR | REARCHITECT",
  "estimatedEffort": "LOW | MEDIUM | HIGH | VERY_HIGH",
  "risks": [...],
  "recommendations": [...],
  "prioritizedActions": [...]
}
```

**Prompt Categories:**
1. **Overall Assessment** — High-level modernization strategy
2. **Service Boundary Detection** — Microservice decomposition analysis
3. **Architecture Recommendation** — Target architecture with justification
4. **Security Assessment** — Vulnerability analysis and remediation
5. **Migration Planning** — Step-by-step migration approach

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 3.2.1 | Design prompt templates (5 categories) | AI/Backend | 3 | 3.1.5 |
| 3.2.2 | Implement context windowing (large codebases) | Backend | 2 | 3.2.1 |
| 3.2.3 | Add structured output parsing (JSON mode) | Backend | 1 | 3.2.1 |
| 3.2.4 | Implement prompt chaining for complex analyses | Backend | 2 | 3.2.1 |
| 3.2.5 | Create prompt evaluation framework | QA | 2 | 3.2.1 |

### 3.3 Microservice Boundary Detection

**AI-Powered Boundary Detection:**
```java
@Service
public class ServiceBoundaryDetector {
    
    private final BedrockService bedrockService;
    private final AnalysisResultRepository analysisRepo;
    
    public ServiceBoundaryResult detectBoundaries(UUID projectId) {
        var analysis = analysisRepo.findByProjectId(projectId);
        
        // Build context for AI
        var context = ServiceBoundaryContext.builder()
            .packages(analysis.getPackageStructure())
            .dependencies(analysis.getInternalDependencies())
            .dataFlow(analysis.getDataFlow())
            .apiEndpoints(analysis.getEndpoints())
            .databaseEntities(analysis.getEntities())
            .messagingTopics(analysis.getMessagingTopics())
            .build();
        
        // AI analysis with structured output
        var prompt = promptEngine.render("service-boundary-detection", context);
        var aiResponse = bedrockService.analyze(prompt);
        
        return ServiceBoundaryResult.builder()
            .suggestedServices(aiResponse.getServices())
            .boundaryRationale(aiResponse.getRationale())
            .dataOwnership(aiResponse.getDataOwnership())
            .communicationPatterns(aiResponse.getCommunication())
            .migrationSequence(aiResponse.getSequence())
            .build();
    }
}
```

**Output Structure:**
```json
{
  "suggestedServices": [
    {
      "name": "order-service",
      "packages": ["com.bookstore.order", "com.bookstore.cart"],
      "responsibilities": ["Order management", "Cart operations"],
      "endpoints": ["/api/orders/**", "/api/cart/**"],
      "dataEntities": ["Order", "OrderItem", "Cart"],
      "estimatedComplexity": "MEDIUM"
    },
    {
      "name": "catalog-service",
      "packages": ["com.bookstore.catalog", "com.bookstore.inventory"],
      "responsibilities": ["Book catalog", "Inventory management"],
      "endpoints": ["/api/books/**", "/api/inventory/**"],
      "dataEntities": ["Book", "Category", "Inventory"],
      "estimatedComplexity": "LOW"
    }
  ],
  "communicationPatterns": [
    {
      "from": "order-service",
      "to": "catalog-service",
      "pattern": "SYNC_REST",
      "description": "Check inventory before order"
    }
  ],
  "migrationSequence": [
    {"order": 1, "service": "catalog-service", "reason": "Least dependencies"},
    {"order": 2, "service": "user-service", "reason": "Independent domain"},
    {"order": 3, "service": "order-service", "reason": "Depends on catalog + user"}
  ]
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 3.3.1 | Implement dependency graph analysis for boundaries | Backend | 2 | Phase 2 |
| 3.3.2 | Create AI prompt for boundary detection | AI/Backend | 2 | 3.2.1 |
| 3.3.3 | Implement boundary validation heuristics | Backend | 1 | 3.3.2 |
| 3.3.4 | Build service boundary visualization UI | Frontend | 3 | 3.3.2 |

### 3.4 Architecture Recommendation Engine

**Recommendation Categories:**
```java
public record ArchitectureRecommendation(
    String targetArchitecture,       // e.g., "ECS Fargate Microservices"
    List<ServiceRecommendation> services,
    InfrastructureRecommendation infrastructure,
    DataArchitectureRecommendation dataArchitecture,
    SecurityRecommendation security,
    OperationalRecommendation operations,
    CostEstimate costEstimate,
    MigrationPlan migrationPlan
) {}

public record InfrastructureRecommendation(
    String computeType,           // ECS_FARGATE, ECS_EC2, EKS, LAMBDA
    String networkTopology,       // Single VPC, Multi-VPC, Transit Gateway
    String loadBalancing,         // ALB, NLB, API Gateway
    String serviceDiscovery,      // Cloud Map, Internal ALB
    String databaseStrategy,      // RDS, Aurora, DynamoDB
    String cachingStrategy,       // ElastiCache, DAX
    String messagingStrategy      // SQS, SNS, EventBridge, MSK
) {}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 3.4.1 | Design recommendation output schema | Backend | 1 | 3.3.2 |
| 3.4.2 | Implement architecture recommendation prompts | AI/Backend | 3 | 3.4.1 |
| 3.4.3 | Build recommendation comparison engine | Backend | 2 | 3.4.2 |
| 3.4.4 | Create architecture recommendation UI | Frontend | 3 | 3.4.2 |

### 3.5 AI-Generated Diagrams and Reports

**Diagram Types:**
1. Current State Architecture (auto-detected)
2. Target State Architecture (recommended)
3. Service Boundary Map
4. Data Flow Diagram
5. Deployment Topology
6. Migration Sequence Diagram

**Diagram Generation (Mermaid):**
```java
@Service
public class DiagramGenerator {
    
    public String generateArchitectureDiagram(ArchitectureRecommendation rec) {
        var prompt = """
            Generate a Mermaid diagram showing the target architecture:
            Services: %s
            Communication: %s
            Infrastructure: %s
            
            Use the 'graph TD' format. Include AWS service icons where appropriate.
            """.formatted(rec.services(), rec.communication(), rec.infrastructure());
        
        return bedrockService.analyze(prompt).getContent();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 3.5.1 | Implement Mermaid diagram generation via AI | Backend | 2 | 3.4.2 |
| 3.5.2 | Create diagram rendering in frontend (Mermaid.js) | Frontend | 1.5 | 3.5.1 |
| 3.5.3 | Build AI assessment summary report | Backend | 2 | 3.4.2 |
| 3.5.4 | Create assessment review UI with drill-down | Frontend | 2 | 3.5.3 |

### Phase 3 Deliverables
- [x] Working Bedrock integration with streaming
- [x] 5 prompt templates producing structured output
- [x] Microservice boundary detection with visualization
- [x] Architecture recommendations with comparisons
- [x] Auto-generated architecture diagrams

### Phase 3 Exit Criteria
- Bookstore app produces valid AI assessment
- Service boundaries correctly identify 4-5 microservices
- Architecture recommendation includes infrastructure details
- Generated diagrams render correctly in the UI

---

## Phase 4 — Infrastructure Generation (Weeks 10–12)

### Objective
Generate production-ready Terraform code from AI recommendations, validate AWS credentials, and orchestrate plan/apply workflows.

### 4.1 Terraform Module Library

**Module Inventory:**

| Module | Purpose | Key Resources |
|--------|---------|---------------|
| `vpc` | Networking | VPC, Subnets, NAT, IGW, Route Tables |
| `ecs-cluster` | Compute | ECS Cluster, Capacity Providers |
| `ecs-service` | Service | Task Def, Service, Auto-Scaling |
| `ecr` | Registry | ECR Repositories, Lifecycle Policies |
| `rds` | Database | RDS Instance/Aurora, Subnet Group, Parameter Group |
| `alb` | Load Balancer | ALB, Listeners, Target Groups |
| `iam` | Security | Roles, Policies, Instance Profiles |
| `security-groups` | Network Security | Security Groups, Rules |
| `cloudwatch` | Monitoring | Log Groups, Alarms, Dashboards |
| `s3` | Storage | Buckets, Policies, Lifecycle |
| `elasticache` | Caching | Redis/Memcached Clusters |
| `sqs` | Messaging | Queues, DLQs, Policies |
| `sns` | Notifications | Topics, Subscriptions |
| `route53` | DNS | Hosted Zones, Records |
| `acm` | Certificates | SSL/TLS Certificates |
| `waf` | Web Firewall | WAF, Rules, IP Sets |
| `secrets-manager` | Secrets | Secrets, Rotation |
| `codepipeline` | CI/CD | Pipeline, CodeBuild Projects |

**Example Module — VPC:**
```hcl
# modules/vpc/main.tf
variable "project_name" {
  type        = string
  description = "Project name for resource naming"
}

variable "environment" {
  type        = string
  description = "Environment (dev, staging, prod)"
}

variable "vpc_cidr" {
  type        = string
  default     = "10.0.0.0/16"
}

variable "availability_zones" {
  type    = list(string)
  default = ["us-east-1a", "us-east-1b", "us-east-1c"]
}

variable "enable_nat_gateway" {
  type    = bool
  default = true
}

locals {
  name_prefix = "${var.project_name}-${var.environment}"
  
  public_subnets = [
    for i, az in var.availability_zones :
    cidrsubnet(var.vpc_cidr, 8, i)
  ]
  
  private_subnets = [
    for i, az in var.availability_zones :
    cidrsubnet(var.vpc_cidr, 8, i + 10)
  ]
  
  database_subnets = [
    for i, az in var.availability_zones :
    cidrsubnet(var.vpc_cidr, 8, i + 20)
  ]
}

resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_hostnames = true
  enable_dns_support   = true
  
  tags = {
    Name        = "${local.name_prefix}-vpc"
    Environment = var.environment
    ManagedBy   = "modernization-platform"
  }
}

resource "aws_subnet" "public" {
  count             = length(var.availability_zones)
  vpc_id            = aws_vpc.main.id
  cidr_block        = local.public_subnets[count.index]
  availability_zone = var.availability_zones[count.index]
  
  map_public_ip_on_launch = true
  
  tags = {
    Name = "${local.name_prefix}-public-${var.availability_zones[count.index]}"
    Tier = "public"
  }
}

resource "aws_subnet" "private" {
  count             = length(var.availability_zones)
  vpc_id            = aws_vpc.main.id
  cidr_block        = local.private_subnets[count.index]
  availability_zone = var.availability_zones[count.index]
  
  tags = {
    Name = "${local.name_prefix}-private-${var.availability_zones[count.index]}"
    Tier = "private"
  }
}

# ... NAT Gateway, Internet Gateway, Route Tables, etc.

output "vpc_id" { value = aws_vpc.main.id }
output "public_subnet_ids" { value = aws_subnet.public[*].id }
output "private_subnet_ids" { value = aws_subnet.private[*].id }
output "database_subnet_ids" { value = aws_subnet.database[*].id }
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 4.1.1 | Create VPC module (multi-AZ, public/private/db subnets) | DevOps | 2 | — |
| 4.1.2 | Create ECS cluster + service modules | DevOps | 3 | 4.1.1 |
| 4.1.3 | Create ECR module with lifecycle policies | DevOps | 1 | — |
| 4.1.4 | Create RDS/Aurora module | DevOps | 2 | 4.1.1 |
| 4.1.5 | Create ALB module with target groups | DevOps | 2 | 4.1.1 |
| 4.1.6 | Create IAM module (roles, policies) | DevOps | 1.5 | — |
| 4.1.7 | Create security groups module | DevOps | 1 | 4.1.1 |
| 4.1.8 | Create supporting modules (CloudWatch, S3, SQS, etc.) | DevOps | 3 | — |
| 4.1.9 | Write module tests (Terratest) | QA | 3 | 4.1.1–4.1.8 |

### 4.2 Terraform Code Generator

**Generator Architecture:**
```java
@Service
public class TerraformGenerator {
    
    private final ModuleRegistry moduleRegistry;
    private final TemplateEngine templateEngine;
    
    public TerraformOutput generate(ArchitectureRecommendation recommendation, 
                                     InfraConfig config) {
        var output = new TerraformOutput();
        
        // 1. Generate main.tf with provider and backend
        output.addFile("main.tf", generateMain(config));
        
        // 2. Generate variables.tf
        output.addFile("variables.tf", generateVariables(recommendation, config));
        
        // 3. Generate module invocations based on recommendation
        output.addFile("network.tf", generateNetworking(recommendation));
        output.addFile("compute.tf", generateCompute(recommendation));
        output.addFile("database.tf", generateDatabase(recommendation));
        output.addFile("loadbalancer.tf", generateLoadBalancer(recommendation));
        output.addFile("security.tf", generateSecurity(recommendation));
        output.addFile("monitoring.tf", generateMonitoring(recommendation));
        
        // 4. Generate terraform.tfvars
        output.addFile("terraform.tfvars", generateTfVars(config));
        
        // 5. Generate outputs.tf
        output.addFile("outputs.tf", generateOutputs(recommendation));
        
        return output;
    }
    
    private String generateCompute(ArchitectureRecommendation rec) {
        var sb = new StringBuilder();
        
        // ECS Cluster
        sb.append(templateEngine.render("ecs-cluster", Map.of(
            "name", rec.getProjectName(),
            "capacityProviders", rec.getComputeConfig().getCapacityProviders()
        )));
        
        // One ECS Service per microservice
        for (var service : rec.getServices()) {
            sb.append(templateEngine.render("ecs-service", Map.of(
                "serviceName", service.getName(),
                "cpu", service.getResourceRequirements().getCpu(),
                "memory", service.getResourceRequirements().getMemory(),
                "desiredCount", service.getScaling().getDesiredCount(),
                "healthCheckPath", service.getHealthCheckPath(),
                "environmentVariables", service.getEnvironmentVariables(),
                "port", service.getPort()
            )));
        }
        
        return sb.toString();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 4.2.1 | Build Terraform template engine | Backend | 2 | 4.1.1–4.1.8 |
| 4.2.2 | Implement networking generator | Backend | 1.5 | 4.2.1 |
| 4.2.3 | Implement compute generator (ECS services) | Backend | 2 | 4.2.1 |
| 4.2.4 | Implement database generator | Backend | 1 | 4.2.1 |
| 4.2.5 | Implement security generator (IAM, SGs) | Backend | 1.5 | 4.2.1 |
| 4.2.6 | Implement monitoring generator | Backend | 1 | 4.2.1 |
| 4.2.7 | Create Terraform preview UI with syntax highlighting | Frontend | 2 | 4.2.1 |

### 4.3 AWS Credential Validation

```java
@Service
public class AwsCredentialValidator {
    
    public ValidationResult validate(AwsCredentials credentials) {
        try {
            var stsClient = StsClient.builder()
                .credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(
                        credentials.getAccessKeyId(),
                        credentials.getSecretAccessKey()
                    )
                ))
                .region(Region.of(credentials.getRegion()))
                .build();
            
            // Verify identity
            var identity = stsClient.getCallerIdentity();
            
            // Check required permissions
            var missingPermissions = checkPermissions(credentials);
            
            return ValidationResult.builder()
                .valid(missingPermissions.isEmpty())
                .accountId(identity.account())
                .arn(identity.arn())
                .region(credentials.getRegion())
                .missingPermissions(missingPermissions)
                .build();
                
        } catch (StsException e) {
            return ValidationResult.invalid("Invalid credentials: " + e.getMessage());
        }
    }
    
    private List<String> checkPermissions(AwsCredentials credentials) {
        // Simulate required actions to verify IAM permissions
        var requiredActions = List.of(
            "ec2:CreateVpc", "ec2:CreateSubnet",
            "ecs:CreateCluster", "ecs:CreateService",
            "rds:CreateDBInstance",
            "elasticloadbalancing:CreateLoadBalancer",
            "iam:CreateRole", "iam:AttachRolePolicy"
        );
        
        // Use IAM SimulatePrincipalPolicy
        return simulatePermissions(credentials, requiredActions);
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 4.3.1 | Implement AWS credential validation service | Backend | 2 | — |
| 4.3.2 | Add permission simulation (IAM SimulatePrincipalPolicy) | Backend | 1 | 4.3.1 |
| 4.3.3 | Create credential input UI with validation feedback | Frontend | 1.5 | 4.3.1 |
| 4.3.4 | Implement secure credential storage (Secrets Manager) | Backend | 1 | 4.3.1 |

### 4.4 Terraform Plan/Apply Orchestration

```java
@Service
public class TerraformOrchestrator {
    
    private final TerraformExecutor executor;
    private final WebSocketService webSocket;
    
    public TerraformPlanResult plan(UUID projectId, UUID infraConfigId) {
        var config = infraConfigRepo.findById(infraConfigId);
        var workspace = prepareWorkspace(config);
        
        // Initialize
        executor.init(workspace);
        
        // Plan with streaming output
        var planResult = executor.plan(workspace, output -> {
            webSocket.sendToProject(projectId, "terraform-plan-output", output);
        });
        
        // Parse plan for summary
        var summary = parsePlanSummary(planResult);
        
        // Store plan
        config.setTerraformPlan(planResult.getRawOutput());
        infraConfigRepo.save(config);
        
        return summary;
    }
    
    public TerraformApplyResult apply(UUID projectId, UUID infraConfigId) {
        var config = infraConfigRepo.findById(infraConfigId);
        var workspace = prepareWorkspace(config);
        
        // Apply with streaming output
        var applyResult = executor.apply(workspace, output -> {
            webSocket.sendToProject(projectId, "terraform-apply-output", output);
        });
        
        // Extract created resources
        var resources = parseCreatedResources(applyResult);
        
        // Update deployment record
        updateDeploymentRecord(projectId, infraConfigId, resources);
        
        return applyResult;
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 4.4.1 | Implement Terraform CLI wrapper (init, plan, apply, destroy) | Backend | 3 | 4.2.1 |
| 4.4.2 | Add WebSocket streaming for Terraform output | Backend | 2 | 4.4.1 |
| 4.4.3 | Implement plan parsing and resource diff display | Backend | 1.5 | 4.4.1 |
| 4.4.4 | Create Terraform execution UI (plan preview, apply button) | Frontend | 3 | 4.4.2 |
| 4.4.5 | Add state management and locking (S3 + DynamoDB) | Backend | 1 | 4.4.1 |
| 4.4.6 | Implement destroy workflow with safeguards | Backend | 1 | 4.4.1 |

### 4.5 Landing Zone Generator

```java
@Service
public class LandingZoneGenerator {
    
    public LandingZoneConfig generate(LandingZoneRequest request) {
        return LandingZoneConfig.builder()
            .networking(generateNetworkingConfig(request))
            .security(generateSecurityConfig(request))
            .logging(generateLoggingConfig(request))
            .governance(generateGovernanceConfig(request))
            .build();
    }
    
    private NetworkingConfig generateNetworkingConfig(LandingZoneRequest request) {
        return NetworkingConfig.builder()
            .vpcCidr(calculateVpcCidr(request.getEnvironments()))
            .availabilityZones(request.getRegion(), 3)
            .subnetStrategy(SubnetStrategy.THREE_TIER)  // Public, Private, DB
            .natGateway(request.getEnvironment() == PROD 
                        ? NatStrategy.PER_AZ 
                        : NatStrategy.SINGLE)
            .vpcEndpoints(List.of("s3", "ecr.api", "ecr.dkr", 
                                   "logs", "secretsmanager"))
            .build();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 4.5.1 | Implement Landing Zone configuration generator | Backend | 2 | 4.2.1 |
| 4.5.2 | Add multi-environment support (dev/staging/prod) | Backend | 1.5 | 4.5.1 |
| 4.5.3 | Create Landing Zone configuration wizard UI | Frontend | 2 | 4.5.1 |

### Phase 4 Deliverables
- [x] 18 Terraform modules, tested and documented
- [x] Code generator producing valid Terraform from recommendations
- [x] AWS credential validation with permission checking
- [x] Plan/apply orchestration with real-time streaming
- [x] Landing Zone generator with best practices

### Phase 4 Exit Criteria
- Generated Terraform for Bookstore app passes `terraform validate`
- `terraform plan` succeeds against a real AWS account
- Full `terraform apply` creates working infrastructure
- Landing Zone includes all security and networking best practices

---

## Phase 5 — Modernization Engine (Weeks 13–16)

### Objective
Automate the containerization and deployment of decomposed services, including Dockerfile generation, image building, ECR pushing, and ECS deployment orchestration.

### 5.1 Dockerfile Generation

**Generator Service:**
```java
@Service
public class DockerfileGenerator {
    
    public DockerfileOutput generate(ServiceDefinition service, 
                                      AnalysisResult analysis) {
        var template = selectTemplate(service, analysis);
        
        return DockerfileOutput.builder()
            .dockerfile(renderDockerfile(template, service))
            .dockerignore(generateDockerignore(service))
            .buildArgs(calculateBuildArgs(service))
            .estimatedImageSize(estimateImageSize(service))
            .build();
    }
    
    private String renderDockerfile(DockerTemplate template, 
                                     ServiceDefinition service) {
        return switch (template) {
            case SPRING_BOOT_LAYERED -> generateSpringBootLayered(service);
            case SPRING_BOOT_NATIVE -> generateSpringBootNative(service);
            case GENERIC_JAVA -> generateGenericJava(service);
        };
    }
    
    private String generateSpringBootLayered(ServiceDefinition service) {
        return """
            # Build stage
            FROM eclipse-temurin:21-jdk-alpine AS builder
            WORKDIR /app
            COPY gradle/ gradle/
            COPY gradlew build.gradle.kts settings.gradle.kts ./
            RUN ./gradlew dependencies --no-daemon
            COPY src/ src/
            RUN ./gradlew bootJar --no-daemon
            
            # Extract layers for better caching
            FROM eclipse-temurin:21-jdk-alpine AS extractor
            WORKDIR /app
            COPY --from=builder /app/build/libs/*.jar app.jar
            RUN java -Djarmode=layertools -jar app.jar extract
            
            # Runtime stage
            FROM eclipse-temurin:21-jre-alpine
            WORKDIR /app
            
            # Security: non-root user
            RUN addgroup -S appgroup && adduser -S appuser -G appgroup
            USER appuser
            
            # Copy layers in order of change frequency
            COPY --from=extractor /app/dependencies/ ./
            COPY --from=extractor /app/spring-boot-loader/ ./
            COPY --from=extractor /app/snapshot-dependencies/ ./
            COPY --from=extractor /app/application/ ./
            
            # Health check
            HEALTHCHECK --interval=30s --timeout=3s --start-period=40s \\
                CMD wget -qO- http://localhost:%d/actuator/health || exit 1
            
            EXPOSE %d
            ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
            """.formatted(service.getPort(), service.getPort());
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.1.1 | Create Dockerfile templates (Spring Boot layered, native, generic) | DevOps | 2 | Phase 4 |
| 5.1.2 | Implement Dockerfile generator with build optimization | Backend | 2 | 5.1.1 |
| 5.1.3 | Add .dockerignore generation | Backend | 0.5 | 5.1.2 |
| 5.1.4 | Implement multi-service Dockerfile generation | Backend | 1 | 5.1.2 |
| 5.1.5 | Create Dockerfile preview and customization UI | Frontend | 2 | 5.1.2 |

### 5.2 Docker Image Build Orchestration

```java
@Service
public class ImageBuildOrchestrator {
    
    private final DockerClient dockerClient;
    private final WebSocketService webSocket;
    
    public BuildResult buildImage(BuildRequest request) {
        var buildParams = CreateImageCmd.builder()
            .dockerfilePath(request.getDockerfilePath())
            .contextPath(request.getContextPath())
            .tags(List.of(
                request.getImageName() + ":latest",
                request.getImageName() + ":" + request.getVersion()
            ))
            .buildArgs(request.getBuildArgs())
            .noCache(request.isNoCache())
            .build();
        
        // Stream build output
        return dockerClient.build(buildParams, event -> {
            webSocket.sendToProject(request.getProjectId(), 
                "docker-build-output", event);
        });
    }
    
    public List<BuildResult> buildAllServices(UUID projectId) {
        var services = serviceRepo.findByProjectId(projectId);
        
        // Build in dependency order (parallel where possible)
        var buildPlan = calculateBuildOrder(services);
        var results = new ArrayList<BuildResult>();
        
        for (var batch : buildPlan.getBatches()) {
            var batchResults = batch.parallelStream()
                .map(service -> buildImage(toBuildRequest(projectId, service)))
                .toList();
            results.addAll(batchResults);
        }
        
        return results;
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.2.1 | Implement Docker build service (local + CodeBuild) | Backend | 3 | 5.1.2 |
| 5.2.2 | Add parallel build support with dependency ordering | Backend | 2 | 5.2.1 |
| 5.2.3 | Implement build caching strategy | Backend | 1 | 5.2.1 |
| 5.2.4 | Create build progress UI with log streaming | Frontend | 2 | 5.2.1 |
| 5.2.5 | Add image vulnerability scanning (ECR scan) | Backend | 1 | 5.2.1 |

### 5.3 ECR Push Automation

```java
@Service
public class EcrPushService {
    
    private final EcrClient ecrClient;
    private final DockerClient dockerClient;
    
    public PushResult pushToEcr(PushRequest request) {
        // 1. Get ECR auth token
        var authToken = ecrClient.getAuthorizationToken(
            GetAuthorizationTokenRequest.builder().build()
        );
        
        // 2. Login to ECR
        var registryUrl = authToken.authorizationData().get(0).proxyEndpoint();
        dockerClient.login(registryUrl, decodeToken(authToken));
        
        // 3. Tag image for ECR
        var ecrTag = "%s/%s:%s".formatted(
            registryUrl, request.getRepositoryName(), request.getTag());
        dockerClient.tag(request.getLocalTag(), ecrTag);
        
        // 4. Push with progress tracking
        return dockerClient.push(ecrTag, progress -> {
            webSocket.sendToProject(request.getProjectId(), 
                "ecr-push-progress", progress);
        });
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.3.1 | Implement ECR authentication and push | Backend | 2 | 5.2.1 |
| 5.3.2 | Add image tagging strategy (semver, git hash) | Backend | 1 | 5.3.1 |
| 5.3.3 | Implement push progress tracking | Backend | 0.5 | 5.3.1 |
| 5.3.4 | Add ECR lifecycle policy management | Backend | 0.5 | 5.3.1 |

### 5.4 ECS Deployment Orchestration

```java
@Service
public class EcsDeploymentOrchestrator {
    
    public DeploymentResult deploy(DeploymentRequest request) {
        var services = request.getServices();
        var deploymentId = UUID.randomUUID();
        
        // 1. Register new task definitions
        var taskDefs = services.stream()
            .map(this::registerTaskDefinition)
            .toList();
        
        // 2. Update ECS services (rolling deployment)
        var deployments = taskDefs.stream()
            .map(taskDef -> updateService(request.getClusterName(), taskDef))
            .toList();
        
        // 3. Wait for stability with progress reporting
        waitForStability(deploymentId, request.getClusterName(), deployments);
        
        // 4. Verify health checks
        var healthResults = verifyHealthChecks(deployments);
        
        // 5. Return endpoints
        return DeploymentResult.builder()
            .deploymentId(deploymentId)
            .status(healthResults.allHealthy() ? SUCCEEDED : FAILED)
            .services(buildServiceEndpoints(deployments))
            .healthChecks(healthResults)
            .build();
    }
    
    private void waitForStability(UUID deploymentId, String cluster, 
                                   List<UpdateServiceResponse> deployments) {
        var waiter = EcsWaiter.builder().client(ecsClient).build();
        
        // Poll every 15 seconds, report progress
        var scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(() -> {
            var status = checkDeploymentProgress(cluster, deployments);
            webSocket.sendToProject(deploymentId, "deployment-progress", status);
        }, 0, 15, TimeUnit.SECONDS);
        
        waiter.waitUntilServicesStable(
            DescribeServicesRequest.builder()
                .cluster(cluster)
                .services(deployments.stream()
                    .map(d -> d.service().serviceName())
                    .toList())
                .build()
        );
        
        scheduler.shutdown();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.4.1 | Implement task definition registration | Backend | 2 | Phase 4 |
| 5.4.2 | Implement ECS service update (rolling deployment) | Backend | 2 | 5.4.1 |
| 5.4.3 | Add deployment stability monitoring | Backend | 2 | 5.4.2 |
| 5.4.4 | Implement rollback mechanism | Backend | 2 | 5.4.2 |
| 5.4.5 | Create deployment dashboard UI | Frontend | 3 | 5.4.2 |

### 5.5 Service Discovery and ALB Configuration

```java
@Service
public class ServiceDiscoveryConfigurator {
    
    public void configureServiceDiscovery(List<ServiceDefinition> services, 
                                           String clusterId) {
        // Create Cloud Map namespace
        var namespace = createNamespace(clusterId);
        
        // Register each service
        for (var service : services) {
            registerServiceDiscovery(namespace, service);
        }
    }
    
    public void configureAlbRouting(List<ServiceDefinition> services, 
                                     String albArn) {
        for (var service : services) {
            // Create target group
            var targetGroup = createTargetGroup(service);
            
            // Create listener rule with path-based routing
            createListenerRule(albArn, targetGroup, service.getPathPattern());
        }
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.5.1 | Implement Cloud Map service discovery | Backend | 2 | 5.4.1 |
| 5.5.2 | Configure ALB path-based routing per service | Backend | 2 | 5.4.1 |
| 5.5.3 | Add service mesh option (App Mesh) | Backend | 2 | 5.5.1 |

### 5.6 Health Check Integration

```java
@Service
public class HealthCheckService {
    
    public HealthStatus checkAllServices(String clusterId) {
        var services = getRunningServices(clusterId);
        
        return services.stream()
            .map(service -> {
                var endpoint = getServiceEndpoint(service);
                var healthPath = service.getHealthCheckPath(); // e.g., /actuator/health
                
                try {
                    var response = httpClient.send(
                        HttpRequest.newBuilder()
                            .uri(URI.create(endpoint + healthPath))
                            .timeout(Duration.ofSeconds(5))
                            .GET()
                            .build(),
                        HttpResponse.BodyHandlers.ofString()
                    );
                    
                    return HealthCheckResult.builder()
                        .serviceName(service.getName())
                        .status(response.statusCode() == 200 ? UP : DOWN)
                        .responseTime(response.headers()
                            .firstValue("X-Response-Time").orElse("unknown"))
                        .details(parseHealthDetails(response.body()))
                        .build();
                        
                } catch (Exception e) {
                    return HealthCheckResult.down(service.getName(), e.getMessage());
                }
            })
            .collect(toHealthStatus());
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 5.6.1 | Implement health check polling service | Backend | 1.5 | 5.4.2 |
| 5.6.2 | Add health status aggregation and alerting | Backend | 1 | 5.6.1 |
| 5.6.3 | Create health dashboard UI | Frontend | 2 | 5.6.1 |

### Phase 5 Deliverables
- [x] Dockerfile generation for all service types
- [x] Automated image build pipeline
- [x] ECR push with vulnerability scanning
- [x] ECS deployment with rolling updates
- [x] Service discovery and load balancing
- [x] Health check monitoring

### Phase 5 Exit Criteria
- Bookstore services build successfully into Docker images
- Images push to ECR and pass vulnerability scan
- Services deploy to ECS and reach healthy state
- ALB routes traffic correctly to all services
- Health checks pass for all deployed services

---

## Phase 6 — CI/CD & Reports (Weeks 17–19)

### Objective
Generate CI/CD pipelines, produce comprehensive PDF reports, build cost estimation, and complete the dashboard experience.

### 6.1 GitHub Actions Generator

```java
@Service
public class GitHubActionsGenerator {
    
    public Map<String, String> generate(CiCdRequest request) {
        var workflows = new HashMap<String, String>();
        
        // Main CI workflow
        workflows.put(".github/workflows/ci.yml", generateCiWorkflow(request));
        
        // CD workflow per environment
        for (var env : request.getEnvironments()) {
            workflows.put(
                ".github/workflows/deploy-%s.yml".formatted(env.getName()),
                generateDeployWorkflow(request, env)
            );
        }
        
        return workflows;
    }
    
    private String generateCiWorkflow(CiCdRequest request) {
        return """
            name: CI Pipeline
            
            on:
              push:
                branches: [main, develop]
              pull_request:
                branches: [main]
            
            env:
              AWS_REGION: %s
              ECR_REGISTRY: %s
            
            jobs:
              test:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4
                  - uses: actions/setup-java@v4
                    with:
                      java-version: '21'
                      distribution: 'temurin'
                      cache: 'gradle'
                  - name: Run tests
                    run: ./gradlew test
                  - name: Run integration tests
                    run: ./gradlew integrationTest
                  - name: Upload test results
                    uses: actions/upload-artifact@v4
                    if: always()
                    with:
                      name: test-results
                      path: '**/build/reports/tests/'
              
              build:
                needs: test
                runs-on: ubuntu-latest
                strategy:
                  matrix:
                    service: [%s]
                steps:
                  - uses: actions/checkout@v4
                  - uses: aws-actions/configure-aws-credentials@v4
                    with:
                      role-to-assume: ${{ secrets.AWS_ROLE_ARN }}
                      aws-region: ${{ env.AWS_REGION }}
                  - uses: aws-actions/amazon-ecr-login@v2
                  - name: Build and push
                    run: |
                      docker build -t $ECR_REGISTRY/${{ matrix.service }}:${{ github.sha }} \\
                        -f services/${{ matrix.service }}/Dockerfile .
                      docker push $ECR_REGISTRY/${{ matrix.service }}:${{ github.sha }}
              
              security-scan:
                needs: build
                runs-on: ubuntu-latest
                steps:
                  - name: Run Trivy vulnerability scanner
                    uses: aquasecurity/trivy-action@master
                    with:
                      image-ref: ${{ env.ECR_REGISTRY }}/${{ matrix.service }}:${{ github.sha }}
                      severity: 'CRITICAL,HIGH'
            """.formatted(
                request.getRegion(),
                request.getEcrRegistry(),
                String.join(", ", request.getServiceNames())
            );
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 6.1.1 | Implement GitHub Actions CI workflow generator | Backend | 2 | Phase 5 |
| 6.1.2 | Implement GitHub Actions CD workflow generator | Backend | 2 | 6.1.1 |
| 6.1.3 | Add matrix build support for multi-service repos | Backend | 1 | 6.1.1 |
| 6.1.4 | Create CI/CD preview and customization UI | Frontend | 2 | 6.1.1 |

### 6.2 CodePipeline Generator

```java
@Service
public class CodePipelineGenerator {
    
    public TerraformOutput generatePipeline(CiCdRequest request) {
        var output = new TerraformOutput();
        
        // CodePipeline
        output.addFile("pipeline.tf", renderPipeline(request));
        
        // CodeBuild projects
        for (var service : request.getServices()) {
            output.addFile("codebuild-%s.tf".formatted(service.getName()),
                renderCodeBuild(service));
        }
        
        // Build specs
        for (var service : request.getServices()) {
            output.addFile("buildspecs/%s-buildspec.yml".formatted(service.getName()),
                renderBuildSpec(service));
        }
        
        // IAM roles
        output.addFile("pipeline-iam.tf", renderPipelineIam(request));
        
        return output;
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 6.2.1 | Implement CodePipeline Terraform generator | Backend | 3 | Phase 4 |
| 6.2.2 | Implement CodeBuild project generator with buildspecs | Backend | 2 | 6.2.1 |
| 6.2.3 | Add approval stage support | Backend | 1 | 6.2.1 |

### 6.3 Report Generator

**Report Types:**

| Report | Contents | Audience |
|--------|----------|----------|
| Executive Summary | Business case, ROI, timeline, risks | C-level, VP |
| Architecture Report | Current/target architecture, decisions, diagrams | Architects, Tech Leads |
| Security Report | Vulnerabilities, compliance, remediation | Security team, CISO |
| Cost Report | AWS cost estimation, comparison, optimization | Finance, Engineering |

**PDF Generation:**
```java
@Service
public class ReportGenerator {
    
    private final PdfService pdfService;
    private final BedrockService bedrockService;
    private final ChartService chartService;
    
    public Report generateExecutiveSummary(UUID projectId) {
        var project = projectRepo.findById(projectId);
        var analysis = analysisRepo.findLatest(projectId);
        var assessment = assessmentRepo.findLatest(projectId);
        var costs = costEstimator.estimate(assessment);
        
        // AI-generated executive narrative
        var narrative = bedrockService.analyze(PromptRequest.builder()
            .template("executive-summary")
            .context(Map.of(
                "project", project,
                "scores", analysis.getScores(),
                "recommendations", assessment.getRecommendations(),
                "costs", costs
            ))
            .build());
        
        // Generate charts
        var charts = List.of(
            chartService.createScoreRadar(analysis.getScores()),
            chartService.createCostComparison(costs),
            chartService.createTimeline(assessment.getMigrationPlan()),
            chartService.createRiskMatrix(assessment.getRisks())
        );
        
        // Build PDF
        return pdfService.generate(PdfTemplate.EXECUTIVE_SUMMARY, Map.of(
            "narrative", narrative,
            "charts", charts,
            "scores", analysis.getScores(),
            "recommendations", assessment.getTopRecommendations(5),
            "timeline", assessment.getMigrationPlan().getTimeline(),
            "costs", costs,
            "risks", assessment.getRisks()
        ));
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 6.3.1 | Implement PDF generation service (iText/OpenPDF) | Backend | 3 | — |
| 6.3.2 | Create Executive Summary report template | Backend | 2 | 6.3.1 |
| 6.3.3 | Create Architecture report template | Backend | 2 | 6.3.1 |
| 6.3.4 | Create Security report template | Backend | 2 | 6.3.1 |
| 6.3.5 | Create Cost report template | Backend | 1.5 | 6.3.1 |
| 6.3.6 | Add chart generation (score radar, cost comparison) | Backend | 2 | 6.3.1 |
| 6.3.7 | Build report download and preview UI | Frontend | 2 | 6.3.1 |

### 6.4 Cost Estimation Engine

```java
@Service
public class CostEstimationEngine {
    
    private final AwsPricingClient pricingClient;
    
    public CostEstimate estimate(ArchitectureRecommendation recommendation) {
        var monthlyTotal = BigDecimal.ZERO;
        var breakdown = new ArrayList<CostLineItem>();
        
        // Compute costs (ECS Fargate)
        for (var service : recommendation.getServices()) {
            var computeCost = calculateFargateCost(
                service.getCpu(), service.getMemory(), 
                service.getDesiredCount(), service.getRegion());
            breakdown.add(new CostLineItem("ECS - " + service.getName(), 
                         computeCost, "compute"));
            monthlyTotal = monthlyTotal.add(computeCost);
        }
        
        // Database costs
        var dbCost = calculateRdsCost(recommendation.getDatabase());
        breakdown.add(new CostLineItem("RDS", dbCost, "database"));
        monthlyTotal = monthlyTotal.add(dbCost);
        
        // Load Balancer
        var albCost = calculateAlbCost(recommendation.getLoadBalancer());
        breakdown.add(new CostLineItem("ALB", albCost, "networking"));
        monthlyTotal = monthlyTotal.add(albCost);
        
        // NAT Gateway
        var natCost = calculateNatCost(recommendation.getNetworking());
        breakdown.add(new CostLineItem("NAT Gateway", natCost, "networking"));
        monthlyTotal = monthlyTotal.add(natCost);
        
        // Data transfer
        var transferCost = estimateDataTransferCost(recommendation);
        breakdown.add(new CostLineItem("Data Transfer", transferCost, "networking"));
        monthlyTotal = monthlyTotal.add(transferCost);
        
        return CostEstimate.builder()
            .monthlyTotal(monthlyTotal)
            .annualTotal(monthlyTotal.multiply(BigDecimal.valueOf(12)))
            .breakdown(breakdown)
            .savingsVsOnPrem(calculateSavings(monthlyTotal, recommendation))
            .reservedInstanceSavings(calculateRiSavings(breakdown))
            .savingsPlanSavings(calculateSpSavings(breakdown))
            .build();
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 6.4.1 | Implement AWS pricing lookup (Pricing API) | Backend | 2 | — |
| 6.4.2 | Calculate compute costs (Fargate, EC2) | Backend | 1 | 6.4.1 |
| 6.4.3 | Calculate database costs (RDS, Aurora) | Backend | 1 | 6.4.1 |
| 6.4.4 | Calculate networking costs (ALB, NAT, transfer) | Backend | 1 | 6.4.1 |
| 6.4.5 | Add reserved instance/savings plan recommendations | Backend | 1 | 6.4.2 |
| 6.4.6 | Create cost breakdown UI with charts | Frontend | 2 | 6.4.1 |

### 6.5 Dashboard Completion

**Dashboard Widgets:**
- Project overview cards (status, last activity)
- Analysis score trends (over time)
- Deployment status summary
- Cost tracking (estimated vs actual)
- Recent activity feed
- Quick actions (start analysis, deploy, generate report)

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 6.5.1 | Build dashboard summary widgets | Frontend | 2 | Phases 2-5 |
| 6.5.2 | Add score trend charts | Frontend | 1.5 | 6.5.1 |
| 6.5.3 | Create activity feed component | Frontend | 1.5 | 6.5.1 |
| 6.5.4 | Implement quick actions | Frontend | 1 | 6.5.1 |

### Phase 6 Deliverables
- [x] GitHub Actions workflow generation
- [x] CodePipeline Terraform generation
- [x] 4 PDF report types with charts
- [x] Cost estimation engine
- [x] Complete dashboard with all widgets

### Phase 6 Exit Criteria
- Generated GitHub Actions workflows pass linting
- PDF reports render correctly with all sections
- Cost estimates are within 20% of AWS Pricing Calculator
- Dashboard shows complete project lifecycle data

---

## Phase 7 — Polish & Production (Weeks 20–22)

### Objective
Harden the platform for production use with multi-tenancy, comprehensive error handling, monitoring, performance optimization, security hardening, and end-to-end validation.

### 7.1 Multi-Tenant Support

```java
@Component
public class TenantContextFilter implements WebFilter {
    
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var jwt = extractJwt(exchange);
        var tenantId = jwt.getClaim("custom:tenant_id");
        
        return chain.filter(exchange)
            .contextWrite(Context.of(TenantContext.KEY, tenantId));
    }
}

@Aspect
@Component
public class TenantIsolationAspect {
    
    @Before("execution(* com.platform..*Repository.*(..))")
    public void enforceTenantIsolation(JoinPoint joinPoint) {
        var tenantId = TenantContext.current();
        // Inject tenant filter into all queries
        var entityManager = getEntityManager();
        entityManager.unwrap(Session.class)
            .enableFilter("tenantFilter")
            .setParameter("tenantId", tenantId);
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.1.1 | Implement tenant context extraction and propagation | Backend | 2 | Phase 6 |
| 7.1.2 | Add tenant isolation to all database queries | Backend | 2 | 7.1.1 |
| 7.1.3 | Implement tenant-scoped resource limits | Backend | 1 | 7.1.1 |
| 7.1.4 | Add tenant management admin UI | Frontend | 2 | 7.1.1 |

### 7.2 Error Handling & Retry Logic

```java
@Configuration
public class ResilienceConfig {
    
    @Bean
    public RetryRegistry retryRegistry() {
        return RetryRegistry.of(RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(500))
            .exponentialBackoffMultiplier(2)
            .retryExceptions(TransientException.class, TimeoutException.class)
            .ignoreExceptions(ValidationException.class, NotFoundException.class)
            .build());
    }
    
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
            .failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .slidingWindowSize(10)
            .permittedNumberOfCallsInHalfOpenState(3)
            .build());
    }
}

@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(AnalysisException.class)
    public ResponseEntity<ErrorResponse> handleAnalysisError(AnalysisException ex) {
        log.error("Analysis failed: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(ErrorResponse.builder()
                .code("ANALYSIS_FAILED")
                .message(ex.getUserMessage())
                .details(ex.getDetails())
                .retryable(ex.isRetryable())
                .build());
    }
    
    @ExceptionHandler(BedrockThrottlingException.class)
    public ResponseEntity<ErrorResponse> handleBedrockThrottle(BedrockThrottlingException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
            .body(ErrorResponse.builder()
                .code("AI_RATE_LIMITED")
                .message("AI service is temporarily busy. Please retry.")
                .retryable(true)
                .build());
    }
}
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.2.1 | Implement global exception handling | Backend | 1.5 | — |
| 7.2.2 | Add retry logic with exponential backoff | Backend | 1 | — |
| 7.2.3 | Implement circuit breaker for external services | Backend | 1 | — |
| 7.2.4 | Add dead letter queues for async operations | Backend | 1 | — |
| 7.2.5 | Create user-friendly error UI with retry actions | Frontend | 1.5 | 7.2.1 |

### 7.3 Monitoring & Observability

**Observability Stack:**
```yaml
# CloudWatch + X-Ray + Prometheus + Grafana
monitoring:
  metrics:
    - platform: CloudWatch
      custom-namespace: ModernizationPlatform
      dimensions:
        - TenantId
        - ServiceName
        - Environment
      key-metrics:
        - AnalysisLatency
        - AITokenUsage
        - DeploymentSuccessRate
        - TerraformApplyDuration
    
  tracing:
    - platform: AWS X-Ray
      sampling-rate: 0.05  # 5% of requests in prod
      segments:
        - API requests
        - Database queries
        - Bedrock calls
        - Terraform operations
    
  logging:
    - platform: CloudWatch Logs
      structured: true
      format: JSON
      retention: 30 days
      log-groups:
        - /platform/api-gateway
        - /platform/analysis-service
        - /platform/ai-service
        - /platform/deployment-service
    
  alerting:
    - error-rate > 5%: PagerDuty
    - latency p99 > 10s: Slack
    - deployment-failure: PagerDuty + Email
    - cost-anomaly > 20%: Email
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.3.1 | Implement structured logging across all services | Backend | 1.5 | — |
| 7.3.2 | Add CloudWatch custom metrics | Backend | 1.5 | — |
| 7.3.3 | Integrate AWS X-Ray distributed tracing | Backend | 2 | — |
| 7.3.4 | Create CloudWatch dashboards | DevOps | 1.5 | 7.3.2 |
| 7.3.5 | Configure alerting rules | DevOps | 1 | 7.3.4 |
| 7.3.6 | Add health check endpoint aggregation | Backend | 0.5 | — |

### 7.4 Performance Optimization

**Optimization Areas:**
| Area | Strategy | Target |
|------|----------|--------|
| API Response Time | Redis caching, pagination | p95 < 500ms |
| Analysis Speed | Parallel analyzers, incremental analysis | < 60s for 100k LOC |
| AI Response Time | Prompt optimization, response streaming | < 30s for assessment |
| Terraform Generation | Template pre-compilation | < 5s |
| Docker Build | Layer caching, multi-stage builds | < 5 min per service |

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.4.1 | Implement Redis caching layer | Backend | 2 | — |
| 7.4.2 | Optimize database queries (N+1, indexes) | Backend | 2 | — |
| 7.4.3 | Add CDN for static assets | DevOps | 0.5 | — |
| 7.4.4 | Implement response compression | Backend | 0.5 | — |
| 7.4.5 | Performance load testing (k6) | QA | 2 | 7.4.1–7.4.4 |

### 7.5 Security Hardening

**Security Checklist:**
- [ ] OWASP Top 10 mitigation
- [ ] Input validation on all endpoints
- [ ] SQL injection prevention (parameterized queries)
- [ ] XSS prevention (CSP headers, output encoding)
- [ ] CSRF protection
- [ ] Rate limiting per tenant
- [ ] Secrets rotation
- [ ] Encryption at rest (RDS, S3, EBS)
- [ ] Encryption in transit (TLS 1.3)
- [ ] WAF rules
- [ ] VPC isolation
- [ ] Security headers (HSTS, X-Frame-Options, etc.)
- [ ] Dependency vulnerability scanning
- [ ] Container image scanning
- [ ] Penetration testing

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.5.1 | Implement rate limiting (per tenant, per endpoint) | Backend | 1.5 | — |
| 7.5.2 | Add WAF with managed rules | DevOps | 1 | — |
| 7.5.3 | Security headers and CSP | Backend | 0.5 | — |
| 7.5.4 | Implement secrets rotation | DevOps | 1 | — |
| 7.5.5 | Run SAST/DAST scanning | QA | 2 | — |
| 7.5.6 | Conduct security review | Security | 3 | 7.5.1–7.5.5 |

### 7.6 Documentation

**Documentation Set:**
| Document | Audience | Format |
|----------|----------|--------|
| API Reference | Developers | OpenAPI/Swagger |
| Architecture Decision Records | Team | Markdown (ADR format) |
| Runbook | Operations | Markdown |
| User Guide | End Users | Web (Docusaurus) |
| Developer Guide | Contributors | Markdown |
| Deployment Guide | DevOps | Markdown |

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.6.1 | Complete API documentation (OpenAPI) | Backend | 2 | — |
| 7.6.2 | Write operations runbook | DevOps | 2 | — |
| 7.6.3 | Create user guide with screenshots | Docs | 3 | — |
| 7.6.4 | Write architecture decision records | Architect | 2 | — |

### 7.7 End-to-End Testing with Bookstore Reference App

**Test Scenario:**
```
1. Create project → Connect Bookstore repository
2. Run analysis → Verify all 5 analyzers produce results
3. Check scores → Verify within expected ranges
4. Run AI assessment → Verify service boundaries (4-5 services)
5. Review recommendations → Verify architecture recommendation
6. Generate Terraform → Verify valid configuration
7. Run terraform plan → Verify no errors
8. Deploy infrastructure → Verify resources created
9. Build Docker images → Verify successful builds
10. Deploy to ECS → Verify services healthy
11. Generate reports → Verify PDF output
12. Teardown → Verify clean destroy
```

**Tasks:**
| # | Task | Owner | Days | Dependencies |
|---|------|-------|------|--------------|
| 7.7.1 | Setup E2E test framework (Playwright + custom) | QA | 2 | — |
| 7.7.2 | Write E2E test for full Bookstore flow | QA | 3 | 7.7.1 |
| 7.7.3 | Run E2E test and fix issues | All | 5 | 7.7.2 |
| 7.7.4 | Performance baseline with Bookstore app | QA | 1 | 7.7.3 |

### Phase 7 Deliverables
- [x] Multi-tenant isolation verified
- [x] Error handling covers all failure modes
- [x] Monitoring dashboards and alerting active
- [x] Performance meets SLA targets
- [x] Security hardening complete
- [x] Documentation published
- [x] Bookstore E2E test passes completely

### Phase 7 Exit Criteria
- Full Bookstore flow completes without manual intervention
- Performance: p95 API < 500ms, analysis < 60s, AI < 30s
- Security: Zero high/critical findings in SAST/DAST
- Monitoring: All dashboards populated, alerts firing correctly
- Multi-tenant: Complete data isolation verified

---

## Implementation Timeline Summary

```
Phase  │ Weeks │ Key Milestone
───────┼───────┼─────────────────────────────────────────
  1    │  1-3  │ Running platform skeleton with auth
  2    │  4-6  │ Complete Java analysis pipeline
  3    │  7-9  │ AI-powered recommendations working
  4    │ 10-12 │ Terraform generation and deployment
  5    │ 13-16 │ Full containerization pipeline
  6    │ 17-19 │ CI/CD and reporting complete
  7    │ 20-22 │ Production-ready platform
```

**Team Composition (Recommended):**
| Role | Count | Phases Active |
|------|-------|---------------|
| Backend Engineer (Senior) | 2 | All |
| Frontend Engineer | 1-2 | All |
| DevOps/Cloud Engineer | 1 | All (heavy in 4-5) |
| AI/ML Engineer | 1 | 3, 6 |
| QA Engineer | 1 | All (heavy in 7) |
| Technical Lead/Architect | 1 | All |

---

# Part 2: Deployment Guide

## Prerequisites

### Required Tools
```bash
# Verify installations
aws --version          # AWS CLI v2.x
terraform --version    # Terraform >= 1.6.0
docker --version       # Docker >= 24.0
node --version         # Node.js >= 20 LTS
java --version         # Java 21 (Temurin)
gradle --version       # Gradle 8.x (or use wrapper)
```

### Required AWS Permissions
The deployment IAM role needs the following managed policies:
- `AmazonECS_FullAccess`
- `AmazonRDSFullAccess`
- `AmazonVPCFullAccess`
- `ElasticLoadBalancingFullAccess`
- `AmazonEC2ContainerRegistryFullAccess`
- `IAMFullAccess` (for service role creation)
- `AmazonCognitoPowerUser`
- `AmazonBedrockFullAccess`
- `CloudWatchFullAccess`
- `AmazonS3FullAccess`
- `SecretsManagerReadWrite`
- `AWSCertificateManagerFullAccess`

> ⚠️ For production, create a custom policy with least-privilege permissions.

---

## AWS Account Setup

### 1. Create Dedicated AWS Account (Recommended)

```bash
# If using AWS Organizations
aws organizations create-account \
  --email platform-prod@yourcompany.com \
  --account-name "Modernization Platform - Production"
```

### 2. Configure AWS CLI Profile

```bash
aws configure --profile modernization-platform
# AWS Access Key ID: [your-key]
# AWS Secret Access Key: [your-secret]
# Default region: us-east-1
# Default output format: json
```

### 3. Enable Required Services

```bash
# Enable Bedrock model access (requires console or API)
aws bedrock put-model-invocation-logging-configuration \
  --profile modernization-platform \
  --logging-config '{
    "cloudWatchConfig": {
      "logGroupName": "/aws/bedrock/model-invocations",
      "roleArn": "arn:aws:iam::ACCOUNT_ID:role/BedrockLoggingRole"
    }
  }'
```

---

## Infrastructure Deployment (The Platform Itself)

### 1. Initialize Terraform Backend

```bash
cd infrastructure/terraform

# Create S3 bucket for state
aws s3 mb s3://modernization-platform-tf-state-ACCOUNT_ID \
  --profile modernization-platform

# Create DynamoDB table for locking
aws dynamodb create-table \
  --table-name modernization-platform-tf-lock \
  --attribute-definitions AttributeName=LockID,AttributeType=S \
  --key-schema AttributeName=LockID,KeyType=HASH \
  --billing-mode PAY_PER_REQUEST \
  --profile modernization-platform
```

### 2. Configure Environment Variables

```bash
# infrastructure/terraform/environments/prod/terraform.tfvars
project_name         = "modernization-platform"
environment          = "prod"
aws_region           = "us-east-1"
vpc_cidr             = "10.0.0.0/16"
availability_zones   = ["us-east-1a", "us-east-1b", "us-east-1c"]

# ECS Configuration
ecs_cluster_name     = "modernization-platform-prod"
service_cpu          = 1024
service_memory       = 2048
desired_count        = 2
min_count            = 2
max_count            = 10

# RDS Configuration
db_instance_class    = "db.r6g.large"
db_engine_version    = "16.1"
db_allocated_storage = 100
db_multi_az          = true

# Domain
domain_name          = "app.modernization-platform.com"
certificate_arn      = "arn:aws:acm:us-east-1:ACCOUNT_ID:certificate/xxx"
```

### 3. Deploy Platform Infrastructure

```bash
cd infrastructure/terraform/environments/prod

# Initialize
terraform init \
  -backend-config="bucket=modernization-platform-tf-state-ACCOUNT_ID" \
  -backend-config="key=prod/terraform.tfstate" \
  -backend-config="region=us-east-1" \
  -backend-config="dynamodb_table=modernization-platform-tf-lock"

# Plan
terraform plan -out=tfplan

# Review plan output carefully, then apply
terraform apply tfplan
```

**Expected resources created:**
- VPC with 3 public, 3 private, 3 database subnets
- NAT Gateways (3x for HA)
- ECS Cluster with Fargate capacity provider
- ALB with HTTPS listener
- RDS PostgreSQL (Multi-AZ)
- ElastiCache Redis cluster
- ECR repositories (7 services)
- CloudWatch log groups
- Security Groups
- IAM roles and policies
- S3 buckets (reports, terraform state for projects)

---

## Database Setup

### 1. Run Schema Migrations

```bash
# Get RDS endpoint from Terraform output
export DB_HOST=$(terraform output -raw rds_endpoint)
export DB_NAME=modernization_platform
export DB_USER=platform_admin
export DB_PASSWORD=$(aws secretsmanager get-secret-value \
  --secret-id modernization-platform/prod/db-password \
  --query 'SecretString' --output text)

# Run Flyway migrations
cd ../../backend
./gradlew :common:flywayMigrate \
  -Pflyway.url="jdbc:postgresql://${DB_HOST}:5432/${DB_NAME}" \
  -Pflyway.user="${DB_USER}" \
  -Pflyway.password="${DB_PASSWORD}"
```

### 2. Create Application Database User

```sql
-- Connect to RDS and create app user
CREATE USER platform_app WITH PASSWORD 'generated-password';
GRANT CONNECT ON DATABASE modernization_platform TO platform_app;
GRANT USAGE ON SCHEMA public TO platform_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO platform_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO platform_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public 
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO platform_app;
```

---

## Cognito Configuration

### 1. User Pool Setup (via Terraform)

The Terraform deployment creates the Cognito User Pool. Verify:

```bash
# Get User Pool ID
aws cognito-idp list-user-pools --max-results 10 \
  --query "UserPools[?Name=='modernization-platform-prod'].Id" \
  --output text

# Get App Client ID
aws cognito-idp list-user-pool-clients \
  --user-pool-id YOUR_USER_POOL_ID \
  --query "UserPoolClients[0].ClientId" \
  --output text
```

### 2. Create Admin User

```bash
aws cognito-idp admin-create-user \
  --user-pool-id YOUR_USER_POOL_ID \
  --username admin@yourcompany.com \
  --user-attributes \
    Name=email,Value=admin@yourcompany.com \
    Name=email_verified,Value=true \
    Name=custom:role,Value=ADMIN \
    Name=custom:tenant_id,Value=default-tenant \
  --temporary-password "TempP@ss123!"
```

### 3. Configure Custom Domain

```bash
aws cognito-idp create-user-pool-domain \
  --user-pool-id YOUR_USER_POOL_ID \
  --domain auth.modernization-platform \
  --custom-domain-config CertificateArn=arn:aws:acm:...
```

---

## Bedrock Model Access

### 1. Request Model Access

```bash
# In AWS Console: Amazon Bedrock → Model access → Request access
# Required models:
# - anthropic.claude-3-5-sonnet-20241022-v2:0
# - anthropic.claude-3-haiku-20240307-v1:0
```

### 2. Verify Access

```bash
aws bedrock list-foundation-models \
  --query "modelSummaries[?contains(modelId, 'claude')].{id:modelId,status:modelLifecycle.status}" \
  --output table
```

### 3. Set Up Model Invocation Logging

```bash
aws bedrock put-model-invocation-logging-configuration \
  --logging-config '{
    "cloudWatchConfig": {
      "logGroupName": "/aws/bedrock/modernization-platform",
      "roleArn": "arn:aws:iam::ACCOUNT_ID:role/BedrockLoggingRole",
      "largeDataDeliveryS3Config": {
        "bucketName": "modernization-platform-bedrock-logs",
        "keyPrefix": "invocations/"
      }
    }
  }'
```

---

## Environment Variables

### ECS Task Definition Environment Variables

```json
{
  "environment": [
    {"name": "SPRING_PROFILES_ACTIVE", "value": "prod"},
    {"name": "SERVER_PORT", "value": "8080"},
    {"name": "AWS_REGION", "value": "us-east-1"},
    {"name": "COGNITO_USER_POOL_ID", "value": "us-east-1_xxxxxxx"},
    {"name": "COGNITO_CLIENT_ID", "value": "xxxxxxxxxxxxxxxxx"},
    {"name": "REDIS_HOST", "value": "platform-redis.xxxxx.cache.amazonaws.com"},
    {"name": "REDIS_PORT", "value": "6379"},
    {"name": "S3_REPORTS_BUCKET", "value": "modernization-platform-reports-prod"},
    {"name": "S3_TERRAFORM_STATE_BUCKET", "value": "modernization-platform-project-states"},
    {"name": "BEDROCK_MODEL_ID", "value": "anthropic.claude-3-5-sonnet-20241022-v2:0"},
    {"name": "TERRAFORM_BINARY_PATH", "value": "/usr/local/bin/terraform"}
  ],
  "secrets": [
    {"name": "DATABASE_URL", "valueFrom": "arn:aws:secretsmanager:us-east-1:ACCOUNT:secret:platform/prod/db-url"},
    {"name": "DATABASE_USERNAME", "valueFrom": "arn:aws:secretsmanager:us-east-1:ACCOUNT:secret:platform/prod/db-user"},
    {"name": "DATABASE_PASSWORD", "valueFrom": "arn:aws:secretsmanager:us-east-1:ACCOUNT:secret:platform/prod/db-password"},
    {"name": "ENCRYPTION_KEY", "valueFrom": "arn:aws:secretsmanager:us-east-1:ACCOUNT:secret:platform/prod/encryption-key"}
  ]
}
```

---

## Docker Build & Push

### 1. Build All Service Images

```bash
# Login to ECR
aws ecr get-login-password --region us-east-1 | \
  docker login --username AWS --password-stdin \
  ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com

# Build and push each service
SERVICES="api-gateway auth-service analysis-service ai-service infra-service deployment-service report-service"
VERSION=$(git rev-parse --short HEAD)

for SERVICE in $SERVICES; do
  echo "Building $SERVICE..."
  docker build \
    -t ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-${SERVICE}:${VERSION} \
    -t ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-${SERVICE}:latest \
    -f backend/${SERVICE}/Dockerfile \
    backend/
  
  echo "Pushing $SERVICE..."
  docker push ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-${SERVICE}:${VERSION}
  docker push ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-${SERVICE}:latest
done
```

### 2. Build Frontend

```bash
# Build React app
cd frontend
npm ci
npm run build

# Build Nginx container
docker build \
  -t ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-frontend:${VERSION} \
  -f Dockerfile .
docker push ACCOUNT_ID.dkr.ecr.us-east-1.amazonaws.com/platform-frontend:${VERSION}
```

---

## ECS Deployment

### 1. Register Task Definitions

```bash
# For each service, register task definition
aws ecs register-task-definition \
  --cli-input-json file://infrastructure/ecs/task-definitions/api-gateway.json

# Repeat for all services...
```

### 2. Create/Update ECS Services

```bash
# Create services (first time)
aws ecs create-service \
  --cluster modernization-platform-prod \
  --service-name api-gateway \
  --task-definition platform-api-gateway:1 \
  --desired-count 2 \
  --launch-type FARGATE \
  --network-configuration '{
    "awsvpcConfiguration": {
      "subnets": ["subnet-xxx", "subnet-yyy"],
      "securityGroups": ["sg-xxx"],
      "assignPublicIp": "DISABLED"
    }
  }' \
  --load-balancers '[{
    "targetGroupArn": "arn:aws:elasticloadbalancing:...",
    "containerName": "api-gateway",
    "containerPort": 8080
  }]'
```

### 3. Verify Deployment

```bash
# Wait for services to stabilize
aws ecs wait services-stable \
  --cluster modernization-platform-prod \
  --services api-gateway auth-service analysis-service ai-service \
             infra-service deployment-service report-service frontend

# Check service status
aws ecs describe-services \
  --cluster modernization-platform-prod \
  --services api-gateway \
  --query "services[0].{status:status,running:runningCount,desired:desiredCount}"
```

---

## DNS & SSL

### 1. Certificate (ACM)

```bash
# Request certificate (if not already done)
aws acm request-certificate \
  --domain-name app.modernization-platform.com \
  --subject-alternative-names "*.modernization-platform.com" \
  --validation-method DNS

# Add DNS validation records (from ACM output)
```

### 2. Route 53 Configuration

```bash
# Create/update A record pointing to ALB
aws route53 change-resource-record-sets \
  --hosted-zone-id YOUR_ZONE_ID \
  --change-batch '{
    "Changes": [{
      "Action": "UPSERT",
      "ResourceRecordSet": {
        "Name": "app.modernization-platform.com",
        "Type": "A",
        "AliasTarget": {
          "HostedZoneId": "ALB_HOSTED_ZONE_ID",
          "DNSName": "your-alb-dns-name.us-east-1.elb.amazonaws.com",
          "EvaluateTargetHealth": true
        }
      }
    }]
  }'
```

---

## Monitoring Setup

### 1. CloudWatch Dashboards

```bash
# Deploy dashboard via Terraform (included in main deployment)
# Or create manually:
aws cloudwatch put-dashboard \
  --dashboard-name "ModernizationPlatform-Prod" \
  --dashboard-body file://infrastructure/monitoring/dashboard.json
```

### 2. Alarms

```bash
# High error rate alarm
aws cloudwatch put-metric-alarm \
  --alarm-name "Platform-HighErrorRate" \
  --metric-name "5XXError" \
  --namespace "AWS/ApplicationELB" \
  --statistic Average \
  --period 60 \
  --threshold 5 \
  --comparison-operator GreaterThanThreshold \
  --evaluation-periods 3 \
  --alarm-actions "arn:aws:sns:us-east-1:ACCOUNT:platform-alerts"

# CPU utilization alarm
aws cloudwatch put-metric-alarm \
  --alarm-name "Platform-HighCPU" \
  --metric-name "CPUUtilization" \
  --namespace "AWS/ECS" \
  --dimensions Name=ClusterName,Value=modernization-platform-prod \
  --statistic Average \
  --period 300 \
  --threshold 80 \
  --comparison-operator GreaterThanThreshold \
  --evaluation-periods 2 \
  --alarm-actions "arn:aws:sns:us-east-1:ACCOUNT:platform-alerts"
```

### 3. Log Insights Queries

```sql
-- Find errors in the last hour
fields @timestamp, @message, service, error_code
| filter @message like /ERROR/
| sort @timestamp desc
| limit 50

-- Analysis duration tracking
fields @timestamp, project_id, duration_ms
| filter event_type = "ANALYSIS_COMPLETE"
| stats avg(duration_ms), max(duration_ms), p95(duration_ms) by bin(1h)
```

---

## Backup Configuration

### 1. RDS Automated Backups

```bash
# Verify backup configuration (set via Terraform)
aws rds describe-db-instances \
  --db-instance-identifier modernization-platform-prod \
  --query "DBInstances[0].{
    BackupWindow:PreferredBackupWindow,
    RetentionPeriod:BackupRetentionPeriod,
    MultiAZ:MultiAZ
  }"

# Expected:
# BackupWindow: 03:00-04:00  (UTC)
# RetentionPeriod: 30
# MultiAZ: true
```

### 2. S3 Versioning and Lifecycle

```bash
# Enable versioning on critical buckets
aws s3api put-bucket-versioning \
  --bucket modernization-platform-reports-prod \
  --versioning-configuration Status=Enabled

# Lifecycle rule for old versions
aws s3api put-bucket-lifecycle-configuration \
  --bucket modernization-platform-reports-prod \
  --lifecycle-configuration '{
    "Rules": [{
      "ID": "ExpireOldVersions",
      "Status": "Enabled",
      "NoncurrentVersionExpiration": {"NoncurrentDays": 90},
      "Filter": {"Prefix": ""}
    }]
  }'
```

### 3. Terraform State Backup

```bash
# Enable versioning on state bucket
aws s3api put-bucket-versioning \
  --bucket modernization-platform-tf-state-ACCOUNT_ID \
  --versioning-configuration Status=Enabled

# Enable cross-region replication for DR
# (configured via Terraform)
```

---

# Part 3: Developer Guide

## Local Development Setup

### 1. Clone and Install

```bash
# Clone repository
git clone git@github.com:yourorg/modernization-platform.git
cd modernization-platform

# Install Java 21
sdk install java 21.0.2-tem  # Using SDKMAN

# Install Node.js 20
nvm install 20
nvm use 20

# Install frontend dependencies
cd frontend && npm ci && cd ..

# Verify Gradle wrapper
./gradlew --version
```

### 2. Start Development Environment

```bash
# Start all infrastructure services
docker compose -f infrastructure/docker/docker-compose.dev.yml up -d

# Wait for services to be healthy
docker compose -f infrastructure/docker/docker-compose.dev.yml ps

# Start backend (with hot-reload)
./gradlew :api-gateway:bootRun --args='--spring.profiles.active=local' &
./gradlew :analysis-service:bootRun --args='--spring.profiles.active=local' &

# Start frontend (with HMR)
cd frontend && npm run dev
```

### 3. Verify Setup

```bash
# Check API health
curl http://localhost:8080/api/health

# Check frontend
open http://localhost:3000

# Check database connection
psql postgresql://platform_user:dev_password@localhost:5432/modernization_platform \
  -c "SELECT 1"
```

### 4. IDE Setup (IntelliJ IDEA)

```
1. Open project root as Gradle project
2. Set SDK to Java 21
3. Enable annotation processing (Lombok)
4. Install plugins: Lombok, Spring Boot, Docker
5. Import code style from .editorconfig
6. Run configuration: Spring Boot with profile=local
```

---

## Code Conventions

### Backend (Java/Spring Boot)

```java
// Package structure per service
com.platform.{service}
├── config/          // Spring configuration classes
├── controller/      // REST controllers
├── dto/             // Request/Response DTOs
├── entity/          // JPA entities
├── exception/       // Custom exceptions
├── mapper/          // MapStruct mappers
├── repository/      // Spring Data repositories
├── service/         // Business logic
└── util/            // Utilities

// Naming conventions
- Controllers: *Controller.java (e.g., ProjectController)
- Services: *Service.java (e.g., AnalysisService)
- Repositories: *Repository.java (e.g., ProjectRepository)
- DTOs: *Request.java, *Response.java
- Entities: Singular nouns (e.g., Project, not Projects)

// Code style
- Use records for DTOs where possible
- Use Optional<T> for nullable return values
- Use @Validated on controller parameters
- Max line length: 120 characters
- Use SLF4J for logging (never System.out)
```

### Frontend (React/TypeScript)

```typescript
// File structure
components/
├── ComponentName/
│   ├── ComponentName.tsx       // Component logic
│   ├── ComponentName.test.tsx  // Tests
│   └── index.ts               // Re-export

// Naming conventions
- Components: PascalCase (e.g., ScoreGauge.tsx)
- Hooks: camelCase with 'use' prefix (e.g., useAnalysis.ts)
- Types: PascalCase with descriptive suffix (e.g., ProjectResponse)
- Constants: UPPER_SNAKE_CASE
- Files: PascalCase for components, camelCase for utilities

// Code style
- Functional components only (no class components)
- Use TypeScript strict mode
- Use React Query for server state
- Use Zustand for client state
- Prefer composition over prop drilling
- Max component size: ~200 lines (split if larger)
```

### Git Conventions

```bash
# Branch naming
feature/TICKET-123-description
bugfix/TICKET-456-description
hotfix/TICKET-789-description

# Commit messages (Conventional Commits)
feat(analysis): add messaging analyzer
fix(deployment): handle ECS timeout gracefully
docs(api): update OpenAPI spec for reports
refactor(scoring): extract base scorer class
test(e2e): add bookstore full-flow test
chore(deps): bump Spring Boot to 3.2.5

# PR title format
[TICKET-123] feat(service): Brief description
```

---

## Adding New Analyzers

### Step-by-Step Guide

```java
// 1. Create analyzer class implementing the Analyzer interface
@Component
public class NewPatternAnalyzer implements Analyzer {
    
    @Override
    public AnalysisCategory getCategory() {
        return AnalysisCategory.NEW_CATEGORY;
    }
    
    @Override
    public AnalysisResult analyze(Path projectRoot) {
        // Your analysis logic
        return AnalysisResult.builder()
            .category(getCategory())
            .data(Map.of(/* results */))
            .build();
    }
}

// 2. Add category to enum
public enum AnalysisCategory {
    STRUCTURE, DEPENDENCY, API, DATABASE, MESSAGING,
    NEW_CATEGORY  // Add here
}

// 3. Register in analyzer orchestrator
// (Automatic via @Component scanning)

// 4. Add scorer if needed
@Component
public class NewCategoryScorer implements Scorer {
    @Override
    public ScoreCategory getCategory() {
        return ScoreCategory.NEW_SCORE;
    }
    
    @Override
    public Score calculate(Map<AnalysisCategory, AnalysisResult> results) {
        // Scoring logic
    }
}

// 5. Add UI component for results display
// frontend/src/components/analysis/NewCategoryResults.tsx

// 6. Write tests
@SpringBootTest
class NewPatternAnalyzerTest {
    @Autowired NewPatternAnalyzer analyzer;
    
    @Test
    void shouldDetectPattern() {
        var result = analyzer.analyze(TEST_PROJECT_PATH);
        assertThat(result.getData()).containsKey("expected-key");
    }
}
```

---

## Adding New Terraform Modules

### Step-by-Step Guide

```bash
# 1. Create module directory
mkdir -p modules/new-module

# 2. Create module files
modules/new-module/
├── main.tf          # Main resources
├── variables.tf     # Input variables
├── outputs.tf       # Output values
├── versions.tf      # Provider versions
└── README.md        # Module documentation

# 3. Write Terratest
infrastructure/tests/new_module_test.go

# 4. Register in ModuleRegistry
```

```java
// 5. Add to TerraformGenerator
@Component
public class NewModuleGenerator implements ModuleGenerator {
    
    @Override
    public String getModuleName() {
        return "new-module";
    }
    
    @Override
    public String generate(ArchitectureRecommendation recommendation) {
        return templateEngine.render("new-module", Map.of(
            "name", recommendation.getProjectName(),
            // ... module-specific vars
        ));
    }
}
```

---

## Testing Strategy

### Test Pyramid

```
         ┌───────────┐
         │   E2E     │  (Playwright) — 5% of tests
         │   Tests   │  Full user flows
         ├───────────┤
         │Integration│  (Spring Boot Test) — 25% of tests
         │  Tests    │  Service interactions, DB, API
         ├───────────┤
         │   Unit    │  (JUnit 5 + Mockito) — 70% of tests
         │   Tests   │  Business logic, algorithms
         └───────────┘
```

**Running Tests:**
```bash
# Unit tests
./gradlew test

# Integration tests
./gradlew integrationTest

# Frontend tests
cd frontend && npm test

# E2E tests (requires running stack)
cd e2e && npx playwright test

# All tests with coverage
./gradlew test integrationTest jacocoTestReport
```

**Coverage Requirements:**
- Backend: ≥ 80% line coverage
- Frontend: ≥ 70% line coverage
- Critical paths (auth, deployment): ≥ 90% branch coverage

---

## PR Workflow

```
1. Create feature branch from 'develop'
2. Implement changes with tests
3. Ensure all checks pass locally:
   - ./gradlew check (compile + test + lint)
   - cd frontend && npm run lint && npm test
4. Push and create PR
5. Automated checks run:
   - Unit tests
   - Integration tests
   - Lint (Checkstyle, ESLint)
   - Security scan (Snyk)
   - Build verification
6. Code review (minimum 1 approval)
7. Squash and merge to 'develop'
8. Release branch created weekly → merged to 'main'
```

---

# Part 4: User Guide

## Getting Started

### 1. Create Your Account

1. Navigate to `https://app.modernization-platform.com`
2. Click **Sign Up**
3. Enter your email and create a password (minimum 12 characters)
4. Verify your email via the confirmation link
5. Complete your profile (name, organization)

### 2. First Login

After logging in, you'll see the **Dashboard** with:
- A welcome wizard for first-time users
- Quick action buttons (Create Project, View Docs)
- Empty project list (you'll populate this next)

---

## Creating a Project

### Step 1: New Project

1. Click **+ New Project** on the dashboard
2. Enter project details:
   - **Name**: A descriptive name (e.g., "Bookstore Application")
   - **Description**: Brief description of the application
   - **Repository URL**: The Git URL of your Java application
   - **Branch**: The branch to analyze (default: `main`)

### Step 2: Connect Repository

1. Select your Git provider (GitHub, GitLab, or Bitbucket)
2. Authenticate:
   - **GitHub**: Click "Connect GitHub" → Authorize the OAuth App
   - **GitLab**: Enter a Personal Access Token with `read_repository` scope
   - **Bitbucket**: Enter an App Password with repository read access
3. The platform verifies access to your repository

### Step 3: Configure AWS (Optional at this stage)

1. Enter AWS credentials for future deployment:
   - Access Key ID and Secret Access Key
   - Target Region
   - Target Account ID
2. The platform validates permissions
3. You can skip this and add credentials later before deployment

---

## Running Analysis

### Start Analysis

1. Navigate to your project → **Analysis** tab
2. Click **Run Analysis**
3. The platform will:
   - Clone your repository (typically 10-30 seconds)
   - Run 5 analyzers in parallel (30-60 seconds)
   - Calculate scores (5 seconds)

### Monitor Progress

A real-time progress indicator shows:
```
✅ Repository cloned (23 seconds)
✅ Package structure analyzed (45 classes, 12 packages)
✅ Dependencies analyzed (38 dependencies)
🔄 API endpoints analyzing... (12/18 controllers)
⬜ Database schema analysis
⬜ Messaging analysis
⬜ Score calculation
```

### View Results

Once complete, you'll see:
- **Score Dashboard** — Four radial gauges showing Cloud Readiness, Container Readiness, Security, and DevOps Maturity scores
- **Detailed Findings** — Expandable sections for each analyzer
- **Issue List** — Prioritized list of findings with severity

---

## Reviewing Recommendations

### AI Assessment

1. Navigate to **Assessment** tab
2. Click **Generate AI Assessment**
3. Wait for AI analysis (typically 20-45 seconds)
4. Review the results:

**Overview Tab:**
- Overall modernization strategy recommendation
- Estimated effort level
- Key risks and considerations

**Service Boundaries Tab:**
- Suggested microservice decomposition
- Interactive service map showing proposed services
- Communication patterns between services
- Recommended migration sequence

**Architecture Tab:**
- Target architecture diagram (interactive)
- Infrastructure recommendations
- Technology stack suggestions
- Comparison of architecture options

**Migration Plan Tab:**
- Step-by-step migration approach
- Timeline estimate
- Resource requirements
- Risk mitigation strategies

### Customize Recommendations

- Click **Adjust Parameters** to modify constraints:
  - Budget range
  - Timeline preferences
  - Technology preferences (e.g., prefer Fargate over EC2)
  - Compliance requirements

---

## Deploying Infrastructure

### Step 1: Review Terraform

1. Navigate to **Infrastructure** tab
2. Review the generated Terraform code
3. Files are organized by concern:
   - `network.tf` — VPC, subnets, routing
   - `compute.tf` — ECS cluster and services
   - `database.tf` — RDS configuration
   - `security.tf` — IAM roles, security groups
   - `monitoring.tf` — CloudWatch, alarms
4. Click any file to view with syntax highlighting
5. You can download all files as a ZIP

### Step 2: Configure Variables

1. Click **Configure** to set deployment parameters:
   - Environment name (dev, staging, prod)
   - Region
   - Instance sizes
   - Desired counts
   - Domain name (optional)
2. Review the populated `terraform.tfvars`

### Step 3: Plan

1. Ensure AWS credentials are configured
2. Click **Run Plan**
3. Review the plan output:
   - Resources to be created (green)
   - Resources to be modified (yellow)
   - Resources to be destroyed (red)
4. Check the cost estimate for the planned resources

### Step 4: Apply

1. After reviewing the plan, click **Apply**
2. Confirm the action in the dialog
3. Monitor the deployment in real-time:
   - Streaming Terraform output
   - Resource creation progress
   - Any errors or warnings
4. Once complete, view:
   - Created resource inventory
   - Endpoints and URLs
   - Connection strings (stored securely)

### Step 5: Deploy Application

1. Navigate to **Deployment** tab
2. Click **Build & Deploy**
3. The platform will:
   - Generate Dockerfiles for each service
   - Build Docker images
   - Push to ECR
   - Deploy to ECS
   - Wait for health checks
4. Monitor progress in real-time:
   ```
   ✅ catalog-service: Image built (2:15)
   ✅ catalog-service: Pushed to ECR
   ✅ catalog-service: Deployed to ECS
   ✅ catalog-service: Health check passed
   🔄 order-service: Building image...
   ⬜ user-service: Queued
   ⬜ payment-service: Queued
   ```

---

## Monitoring Deployments

### Deployment Dashboard

After deployment, the dashboard shows:
- **Service Health** — Green/yellow/red status for each service
- **Endpoints** — URLs for each service and the load balancer
- **Metrics** — CPU, memory, request count per service
- **Logs** — Searchable aggregated logs

### Health Checks

The platform continuously monitors:
- HTTP health endpoints (every 30s)
- ECS task status
- Resource utilization (CPU, memory)
- Error rates

### Rollback

If issues are detected:
1. Navigate to **Deployment** → **History**
2. Select the previous healthy deployment
3. Click **Rollback**
4. Confirm the action
5. Monitor the rollback progress

### Reports

Generate comprehensive reports at any time:
1. Navigate to **Reports** tab
2. Select report type(s):
   - Executive Summary
   - Architecture Report
   - Security Report
   - Cost Report
3. Click **Generate**
4. Download as PDF

---

# Part 5: Reference Implementation

## Overview — Bookstore Application

The Bookstore application is a monolithic Java/Spring Boot application used as the reference implementation to validate the platform end-to-end.

**Application Characteristics:**
| Attribute | Value |
|-----------|-------|
| Language | Java 17 |
| Framework | Spring Boot 2.7 |
| Build Tool | Maven |
| Database | PostgreSQL |
| ORM | JPA/Hibernate |
| APIs | REST (Spring MVC) |
| Auth | Spring Security (Basic) |
| Messaging | None (synchronous) |
| Lines of Code | ~15,000 |
| Classes | 85 |
| Packages | 14 |

**Package Structure:**
```
com.bookstore
├── config/           (3 classes)
├── controller/       (6 controllers)
├── dto/              (12 DTOs)
├── entity/           (8 entities)
├── exception/        (4 exceptions)
├── repository/       (8 repositories)
├── service/          (7 services)
├── security/         (3 classes)
└── util/             (4 utilities)
```

---

## Expected Analysis Results

### Package Structure Analysis
```json
{
  "totalPackages": 14,
  "totalClasses": 85,
  "layering": "MVC (Controller → Service → Repository)",
  "coupling": {
    "average": 3.2,
    "highest": {
      "package": "com.bookstore.service",
      "couplingScore": 7,
      "reason": "OrderService depends on 5 other services"
    }
  },
  "cohesion": {
    "average": 0.72,
    "lowest": {
      "package": "com.bookstore.util",
      "cohesionScore": 0.3,
      "reason": "Mixed unrelated utilities"
    }
  }
}
```

### Dependency Analysis
```json
{
  "buildTool": "MAVEN",
  "totalDependencies": 38,
  "frameworks": {
    "springBoot": "2.7.x",
    "springData": "2.7.x",
    "springSecurity": "5.7.x"
  },
  "cloudSdks": [],
  "vulnerabilities": [
    {
      "dependency": "log4j-core:2.14.1",
      "severity": "CRITICAL",
      "cve": "CVE-2021-44228"
    }
  ],
  "outdatedDeps": 12
}
```

### API Analysis
```json
{
  "totalEndpoints": 24,
  "controllers": [
    "BookController (6 endpoints)",
    "OrderController (5 endpoints)",
    "UserController (4 endpoints)",
    "CartController (4 endpoints)",
    "CategoryController (3 endpoints)",
    "ReviewController (2 endpoints)"
  ],
  "httpMethods": {
    "GET": 12, "POST": 7, "PUT": 3, "DELETE": 2
  },
  "apiStyle": "REST",
  "authentication": "BASIC_AUTH",
  "documentation": "NONE"
}
```

### Database Analysis
```json
{
  "ormType": "JPA_HIBERNATE",
  "entities": ["Book", "Category", "User", "Order", "OrderItem", "Cart", "CartItem", "Review"],
  "repositories": 8,
  "databaseType": "POSTGRESQL",
  "connectionPooling": "HIKARI",
  "transactionManagement": "DECLARATIVE (@Transactional)"
}
```

### Scores
```json
{
  "cloudReadiness": 58,
  "containerReadiness": 72,
  "security": 45,
  "devopsMaturity": 30
}
```

**Score Details:**
- Cloud Readiness (58/100): Hardcoded configs (-10), local file storage (-15), no health endpoint (-8), session affinity (-12), basic externalization (+3)
- Container Readiness (72/100): Uses embedded Tomcat (+10), no Dockerfile (-5), configurable port (+5), no graceful shutdown (-8), reasonable size (+0)
- Security (45/100): Basic auth only (-15), no HTTPS config (-10), vulnerable dependency (-20), no input validation on some endpoints (-10)
- DevOps (30/100): No CI/CD (-25), no Dockerfile (-10), no IaC (-20), has version control (+5), has README (+5), no tests (-15), has build tool (+5)

---

## Expected AI Recommendations

### Overall Strategy
```json
{
  "modernizationStrategy": "REARCHITECT",
  "overallAssessment": "The Bookstore application is a well-structured monolith suitable for decomposition into microservices. The clear MVC layering and domain separation make it a good candidate for strangler-fig migration to AWS ECS Fargate.",
  "estimatedEffort": "MEDIUM",
  "estimatedTimeline": "8-12 weeks"
}
```

### Suggested Service Boundaries
```json
{
  "services": [
    {
      "name": "catalog-service",
      "packages": ["com.bookstore.controller.BookController", "com.bookstore.controller.CategoryController", "com.bookstore.service.BookService", "com.bookstore.service.CategoryService"],
      "entities": ["Book", "Category"],
      "endpoints": ["/api/books/**", "/api/categories/**"],
      "complexity": "LOW"
    },
    {
      "name": "user-service",
      "packages": ["com.bookstore.controller.UserController", "com.bookstore.service.UserService", "com.bookstore.security.*"],
      "entities": ["User"],
      "endpoints": ["/api/users/**", "/api/auth/**"],
      "complexity": "MEDIUM"
    },
    {
      "name": "order-service",
      "packages": ["com.bookstore.controller.OrderController", "com.bookstore.controller.CartController", "com.bookstore.service.OrderService", "com.bookstore.service.CartService"],
      "entities": ["Order", "OrderItem", "Cart", "CartItem"],
      "endpoints": ["/api/orders/**", "/api/cart/**"],
      "complexity": "HIGH"
    },
    {
      "name": "review-service",
      "packages": ["com.bookstore.controller.ReviewController", "com.bookstore.service.ReviewService"],
      "entities": ["Review"],
      "endpoints": ["/api/reviews/**"],
      "complexity": "LOW"
    }
  ],
  "migrationSequence": [
    {"order": 1, "service": "catalog-service", "reason": "Read-heavy, no dependencies on other services"},
    {"order": 2, "service": "review-service", "reason": "Simple domain, depends only on catalog"},
    {"order": 3, "service": "user-service", "reason": "Cross-cutting but well-isolated"},
    {"order": 4, "service": "order-service", "reason": "Most complex, depends on catalog + user"}
  ]
}
```

### Architecture Recommendation
```json
{
  "targetArchitecture": "ECS Fargate Microservices",
  "infrastructure": {
    "compute": "ECS_FARGATE",
    "networking": "Single VPC, 3 AZs, public/private/db subnets",
    "loadBalancing": "ALB with path-based routing",
    "serviceDiscovery": "AWS Cloud Map",
    "database": "RDS PostgreSQL (shared initially, per-service later)",
    "caching": "ElastiCache Redis (shared session + catalog cache)",
    "messaging": "SQS for async order processing (new)",
    "cicd": "GitHub Actions + ECR + ECS Deploy"
  }
}
```

---

## Generated Terraform

### network.tf (excerpt)
```hcl
module "vpc" {
  source = "./modules/vpc"
  
  project_name       = "bookstore"
  environment        = "prod"
  vpc_cidr           = "10.0.0.0/16"
  availability_zones = ["us-east-1a", "us-east-1b", "us-east-1c"]
  enable_nat_gateway = true
}

module "security_groups" {
  source = "./modules/security-groups"
  
  vpc_id       = module.vpc.vpc_id
  project_name = "bookstore"
  environment  = "prod"
  
  services = {
    "catalog-service" = { port = 8081 }
    "user-service"    = { port = 8082 }
    "order-service"   = { port = 8083 }
    "review-service"  = { port = 8084 }
  }
}
```

### compute.tf (excerpt)
```hcl
module "ecs_cluster" {
  source = "./modules/ecs-cluster"
  
  cluster_name = "bookstore-prod"
  capacity_providers = ["FARGATE", "FARGATE_SPOT"]
  
  default_capacity_provider_strategy = [
    { capacity_provider = "FARGATE", weight = 1, base = 1 },
    { capacity_provider = "FARGATE_SPOT", weight = 3 }
  ]
}

module "catalog_service" {
  source = "./modules/ecs-service"
  
  cluster_id        = module.ecs_cluster.cluster_id
  service_name      = "catalog-service"
  cpu               = 512
  memory            = 1024
  desired_count     = 2
  container_port    = 8081
  health_check_path = "/actuator/health"
  
  environment_variables = {
    SPRING_PROFILES_ACTIVE = "prod"
    DATABASE_URL           = module.rds.connection_string
    REDIS_HOST             = module.redis.endpoint
  }
  
  subnet_ids         = module.vpc.private_subnet_ids
  security_group_ids = [module.security_groups.service_sg_ids["catalog-service"]]
  target_group_arn   = module.alb.target_group_arns["catalog-service"]
}

# ... similar blocks for user-service, order-service, review-service
```

### database.tf (excerpt)
```hcl
module "rds" {
  source = "./modules/rds"
  
  identifier          = "bookstore-prod"
  engine              = "postgres"
  engine_version      = "16.1"
  instance_class      = "db.t3.medium"
  allocated_storage   = 50
  
  database_name       = "bookstore"
  master_username     = "bookstore_admin"
  
  vpc_id              = module.vpc.vpc_id
  subnet_ids          = module.vpc.database_subnet_ids
  allowed_security_groups = values(module.security_groups.service_sg_ids)
  
  multi_az            = true
  backup_retention    = 7
  deletion_protection = true
}
```

---

## Generated Dockerfiles

### catalog-service/Dockerfile
```dockerfile
# Build stage
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

COPY gradle/ gradle/
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY services/catalog-service/build.gradle.kts services/catalog-service/
RUN ./gradlew :services:catalog-service:dependencies --no-daemon

COPY services/catalog-service/src services/catalog-service/src
COPY common/ common/
RUN ./gradlew :services:catalog-service:bootJar --no-daemon

# Extract layers
FROM eclipse-temurin:21-jdk-alpine AS extractor
WORKDIR /app
COPY --from=builder /app/services/catalog-service/build/libs/*.jar app.jar
RUN java -Djarmode=layertools -jar app.jar extract

# Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=extractor /app/dependencies/ ./
COPY --from=extractor /app/spring-boot-loader/ ./
COPY --from=extractor /app/snapshot-dependencies/ ./
COPY --from=extractor /app/application/ ./

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s \
    CMD wget -qO- http://localhost:8081/actuator/health || exit 1

EXPOSE 8081
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

---

## Deployment Result

### Deployed Resources
```
┌─────────────────────────────────────────────────────────────────┐
│                        AWS Account                               │
├─────────────────────────────────────────────────────────────────┤
│  VPC: 10.0.0.0/16                                               │
│  ├── Public Subnets (3x AZ): NAT Gateway, ALB                  │
│  ├── Private Subnets (3x AZ): ECS Tasks                        │
│  └── Database Subnets (3x AZ): RDS                             │
│                                                                  │
│  ECS Cluster: bookstore-prod                                     │
│  ├── catalog-service  (2 tasks, 512 CPU, 1GB RAM)               │
│  ├── user-service     (2 tasks, 512 CPU, 1GB RAM)               │
│  ├── order-service    (2 tasks, 1024 CPU, 2GB RAM)              │
│  └── review-service   (2 tasks, 256 CPU, 512MB RAM)             │
│                                                                  │
│  ALB: bookstore-prod-alb                                         │
│  ├── /api/books/**     → catalog-service                         │
│  ├── /api/categories/**→ catalog-service                         │
│  ├── /api/users/**     → user-service                            │
│  ├── /api/auth/**      → user-service                            │
│  ├── /api/orders/**    → order-service                           │
│  ├── /api/cart/**      → order-service                           │
│  └── /api/reviews/**   → review-service                          │
│                                                                  │
│  RDS: bookstore-prod (db.t3.medium, Multi-AZ)                   │
│  ElastiCache: bookstore-redis (cache.t3.micro)                  │
│  ECR: 4 repositories                                             │
│  CloudWatch: 4 log groups, 8 alarms, 1 dashboard                │
└─────────────────────────────────────────────────────────────────┘
```

### Endpoints
```
Application URL:  https://bookstore.example.com
ALB DNS:          bookstore-prod-alb-123456.us-east-1.elb.amazonaws.com

Service Endpoints:
  catalog-service:  https://bookstore.example.com/api/books
  user-service:     https://bookstore.example.com/api/users
  order-service:    https://bookstore.example.com/api/orders
  review-service:   https://bookstore.example.com/api/reviews

Internal Service Discovery:
  catalog-service.bookstore.local:8081
  user-service.bookstore.local:8082
  order-service.bookstore.local:8083
  review-service.bookstore.local:8084
```

### Cost Estimate (Monthly)
```
┌─────────────────────────────────────┬──────────┐
│ Resource                            │ Monthly  │
├─────────────────────────────────────┼──────────┤
│ ECS Fargate (8 tasks)               │   $145   │
│ RDS PostgreSQL (db.t3.medium, M-AZ) │   $138   │
│ ALB                                 │    $22   │
│ NAT Gateway (3x)                    │    $99   │
│ ElastiCache (cache.t3.micro)        │    $13   │
│ ECR Storage                         │     $3   │
│ CloudWatch                          │    $15   │
│ Data Transfer                       │    $25   │
│ S3                                  │     $2   │
├─────────────────────────────────────┼──────────┤
│ TOTAL                               │  ~$462   │
│ With Reserved Instances (1yr)       │  ~$320   │
│ With Savings Plans (1yr)            │  ~$340   │
└─────────────────────────────────────┴──────────┘
```

### Health Check Results
```json
{
  "overall": "HEALTHY",
  "services": [
    {"name": "catalog-service", "status": "UP", "responseTime": "45ms"},
    {"name": "user-service", "status": "UP", "responseTime": "52ms"},
    {"name": "order-service", "status": "UP", "responseTime": "68ms"},
    {"name": "review-service", "status": "UP", "responseTime": "38ms"}
  ],
  "dependencies": {
    "database": "UP",
    "redis": "UP",
    "sqs": "UP"
  }
}
```

---

## Appendix A: Technology Stack Summary

| Layer | Technology | Version |
|-------|-----------|---------|
| Backend | Java | 21 (Temurin) |
| Backend Framework | Spring Boot | 3.2.x |
| API Gateway | Spring Cloud Gateway | 4.1.x |
| Frontend | React | 18.x |
| Frontend Build | Vite | 5.x |
| Frontend Language | TypeScript | 5.x |
| State Management | Zustand + React Query | Latest |
| UI Library | shadcn/ui + Tailwind CSS | Latest |
| Database | PostgreSQL | 16.x |
| Caching | Redis | 7.x |
| Container Runtime | Docker | 24.x |
| Container Orchestration | AWS ECS Fargate | Latest |
| IaC | Terraform | ≥ 1.6 |
| CI/CD | GitHub Actions | Latest |
| AI | Amazon Bedrock (Claude) | 3.5 Sonnet |
| Monitoring | CloudWatch + X-Ray | Latest |
| Auth | Amazon Cognito | Latest |
| DNS | Route 53 | — |
| CDN | CloudFront | — |
| Load Balancer | ALB | — |

---

## Appendix B: Risk Register

| Risk | Probability | Impact | Mitigation |
|------|-------------|--------|------------|
| Bedrock rate limiting during peak | Medium | High | Implement queue with backoff, cache responses |
| Terraform state corruption | Low | Critical | State locking, versioned S3, regular backups |
| Large repositories exceeding analysis timeout | Medium | Medium | Incremental analysis, size limits, async processing |
| AI hallucination in recommendations | Medium | High | Validation heuristics, human review step |
| Multi-tenant data leakage | Low | Critical | Row-level security, integration tests, penetration testing |
| Dependency vulnerability in generated code | High | Medium | Automated scanning, alert notifications |
| Cost overrun from Bedrock usage | Medium | Medium | Token budgets per tenant, usage monitoring |
| ECS deployment failures during apply | Medium | Medium | Rollback automation, blue-green deployment |

---

## Appendix C: Decision Log

| # | Decision | Rationale | Date |
|---|----------|-----------|------|
| 1 | ECS Fargate over EKS | Simpler operations, sufficient for target apps | Week 1 |
| 2 | Spring Boot over Quarkus | Team expertise, ecosystem maturity | Week 1 |
| 3 | Claude 3.5 Sonnet over GPT-4 | Best code understanding, AWS-native integration | Week 1 |
| 4 | Terraform over CDK | Multi-cloud potential, industry standard | Week 1 |
| 5 | Monorepo over polyrepo | Simplified dependency management, atomic changes | Week 1 |
| 6 | PostgreSQL over DynamoDB | Relational data model, complex queries needed | Week 1 |
| 7 | React over Angular | Team preference, smaller bundle, faster dev | Week 1 |
| 8 | Zustand over Redux | Less boilerplate, simpler mental model | Week 1 |
| 9 | Mermaid over custom diagrams | AI can generate, browser-native rendering | Week 7 |
| 10 | GitHub Actions over Jenkins | Modern, managed, native Git integration | Week 17 |

---

*End of Document*
