# System Architecture Document
## AI-Powered Application Modernization Platform

| Document Info | |
|---|---|
| **Version** | 1.0.0 |
| **Status** | Draft |
| **Last Updated** | 2026-07-23 |
| **Classification** | Internal – Architecture |
| **Platform Codename** | ModernizeAI |

---

## Table of Contents

1. [System Overview](#1-system-overview)
2. [Architecture Principles](#2-architecture-principles)
3. [High-Level Architecture](#3-high-level-architecture)
4. [Component Architecture](#4-component-architecture)
5. [Data Flow](#5-data-flow)
6. [Technology Stack](#6-technology-stack)
7. [Security Architecture](#7-security-architecture)
8. [Deployment Architecture](#8-deployment-architecture)
9. [Integration Points](#9-integration-points)
10. [Scalability & Performance](#10-scalability--performance)

---

## 1. System Overview

### 1.1 Platform Purpose

The AI-Powered Application Modernization Platform (**ModernizeAI**) is an enterprise-grade platform that automates the assessment, planning, and execution of application modernization journeys. Inspired by AWS Migration Hub, AWS Transform, and AWS Prescriptive Guidance, the platform leverages generative AI (Amazon Bedrock) to analyze legacy codebases, recommend modernization strategies, generate cloud-native infrastructure-as-code, and deploy fully modernized applications to AWS.

The platform transforms what traditionally requires weeks of manual assessment and months of re-architecture into an AI-accelerated workflow that delivers:
- Automated codebase analysis and dependency mapping
- AI-driven modernization strategy recommendations (6R strategies)
- Automated decomposition of monoliths into microservices
- Generated Terraform infrastructure code
- Complete CI/CD pipeline generation
- One-click deployment to AWS with Landing Zone compliance

### 1.2 Target Users

| User Persona | Role | Primary Use Case |
|---|---|---|
| **Cloud Architects** | Solution design & technical leadership | Define modernization strategies, review AI recommendations |
| **Platform Engineers** | Infrastructure & deployment automation | Configure landing zones, review generated Terraform |
| **Application Developers** | Code owners & maintainers | Understand service boundaries, validate decomposition |
| **Engineering Managers** | Delivery oversight | Track modernization progress, review risk assessments |
| **DevOps Engineers** | CI/CD & operational readiness | Review generated pipelines, configure monitoring |
| **Consultants** | Customer-facing advisory | Accelerate customer engagements with repeatable patterns |

### 1.3 Business Value

| Value Driver | Description | Impact |
|---|---|---|
| **Time-to-Modernize** | Reduces assessment from weeks to hours | 80% reduction |
| **Consistency** | Repeatable patterns across engagements | Standardized output |
| **Risk Reduction** | AI identifies dependencies & breaking changes early | Fewer production incidents |
| **Cost Optimization** | Right-sized infrastructure recommendations | 30-50% cost savings |
| **Knowledge Capture** | Patterns learned from each engagement improve the platform | Compound returns |
| **Scale** | Enables parallel modernization of multiple applications | 10x throughput |

### 1.4 Reference Implementation

The platform uses the **Bookstore Spring Boot to ECS** project as its primary reference implementation, demonstrating:
- Monolithic Spring Boot application → containerized microservices on ECS
- Manual deployment → automated CI/CD with CodePipeline
- Single database → decomposed data stores per service
- Monolithic infrastructure → Terraform-managed per-service infrastructure

---

## 2. Architecture Principles

### 2.1 AWS Well-Architected Framework Alignment

The platform adheres to the six pillars of the AWS Well-Architected Framework:

#### 2.1.1 Operational Excellence

| Principle | Implementation |
|---|---|
| Infrastructure as Code | All platform infrastructure defined in Terraform |
| Observability | Structured logging, distributed tracing (X-Ray), CloudWatch dashboards |
| Runbook Automation | Automated incident response via EventBridge + Lambda |
| Small, reversible changes | Feature flags, canary deployments, automated rollback |
| Continuous improvement | Feedback loops from deployments feed AI model refinement |

#### 2.1.2 Security

| Principle | Implementation |
|---|---|
| Zero Trust | Every request authenticated and authorized at every layer |
| Least Privilege | Fine-grained IAM roles per service, no shared credentials |
| Defense in Depth | WAF → ALB → Security Groups → NACLs → Encryption |
| Data Protection | Encryption at rest (KMS) and in transit (TLS 1.3) |
| Automated Compliance | Config Rules, Security Hub, GuardDuty integration |

#### 2.1.3 Reliability

| Principle | Implementation |
|---|---|
| Multi-AZ deployment | All services deployed across 3 AZs |
| Circuit breakers | Resilience4j patterns in all service-to-service calls |
| Graceful degradation | Platform functions with reduced AI capabilities during outages |
| Automated recovery | ECS auto-restart, Aurora failover, SQS dead-letter queues |
| Chaos engineering | Fault injection testing via AWS FIS |

#### 2.1.4 Performance Efficiency

| Principle | Implementation |
|---|---|
| Right-sizing | ECS Fargate with auto-scaling based on demand |
| Caching | ElastiCache (Redis) for session, analysis results, and API responses |
| Asynchronous processing | SQS + Step Functions for long-running analysis tasks |
| CDN delivery | CloudFront for static assets and API caching |
| Database optimization | Aurora read replicas, connection pooling |

#### 2.1.5 Cost Optimization

| Principle | Implementation |
|---|---|
| Pay-per-use | Fargate (no idle EC2), Bedrock (per-token pricing) |
| Tiered storage | S3 Intelligent-Tiering for analysis artifacts |
| Reserved capacity | Savings Plans for baseline compute |
| Cost allocation | Tags per tenant, project, and environment |
| Waste detection | Automated cleanup of unused resources |

#### 2.1.6 Sustainability

| Principle | Implementation |
|---|---|
| Efficient workloads | Batch processing during off-peak hours |
| Right-sized resources | Auto-scaling to zero during inactivity |
| Regional selection | Deploy in regions with lower carbon intensity |
| Managed services | Leveraging AWS-optimized managed services |

### 2.2 Design Principles

| # | Principle | Rationale |
|---|---|---|
| 1 | **Modular & Extensible** | New language analyzers and deployment targets pluggable without core changes |
| 2 | **Event-Driven** | Loose coupling between components via EventBridge |
| 3 | **API-First** | All capabilities exposed via versioned REST APIs |
| 4 | **AI-Augmented, Human-Governed** | AI recommends, humans approve critical decisions |
| 5 | **Multi-Tenant by Design** | Isolated data, shared compute, per-tenant configuration |
| 6 | **GitOps Native** | All generated artifacts stored in Git, deployments triggered by commits |
| 7 | **Idempotent Operations** | All operations safe to retry without side effects |
| 8 | **Progressive Disclosure** | Simple defaults with expert overrides available |

---

## 3. High-Level Architecture

### 3.1 Architecture Diagram (Logical)

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              PRESENTATION LAYER                                   │
│  ┌─────────────────────────────────────────────────────────────────────────┐     │
│  │                    React + TypeScript SPA (CloudFront)                    │     │
│  │  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────────┐  │     │
│  │  │Dashboard │ │Assessment│ │Strategy  │ │Deployment│ │   Reports    │  │     │
│  │  │  Module  │ │  Wizard  │ │  Planner │ │  Console │ │   Viewer     │  │     │
│  │  └──────────┘ └──────────┘ └──────────┘ └──────────┘ └──────────────┘  │     │
│  └─────────────────────────────────────────────────────────────────────────┘     │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        │
                                        ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                                API GATEWAY LAYER                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐     │
│  │           Amazon API Gateway (REST + WebSocket) + WAF + Cognito          │     │
│  └─────────────────────────────────────────────────────────────────────────┘     │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        │
                                        ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              APPLICATION LAYER                                    │
│                                                                                   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐    │
│  │  Backend API │  │  AI Service  │  │    Git       │  │  Modernization   │    │
│  │ (Spring Boot)│  │    Layer     │  │  Analyzer    │  │     Engine       │    │
│  │              │  │  (Bedrock)   │  │  Service     │  │                  │    │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘  └────────┬─────────┘    │
│         │                  │                  │                    │              │
│  ┌──────┴───────┐  ┌──────┴───────┐  ┌──────┴───────┐  ┌────────┴─────────┐    │
│  │  Terraform   │  │  Deployment  │  │    Report    │  │   Landing Zone   │    │
│  │  Generator   │  │    Engine    │  │  Generator   │  │     Module       │    │
│  └──────────────┘  └──────────────┘  └──────────────┘  └──────────────────┘    │
│                                                                                   │
│  ┌──────────────┐  ┌──────────────┐                                              │
│  │   CI/CD      │  │    Auth      │                                              │
│  │  Generator   │  │   Module     │                                              │
│  └──────────────┘  └──────────────┘                                              │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        │
                                        ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                                DATA LAYER                                         │
│                                                                                   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐    │
│  │   Aurora     │  │  ElastiCache │  │      S3      │  │   DynamoDB       │    │
│  │ PostgreSQL   │  │   (Redis)    │  │  (Artifacts) │  │  (Sessions/Jobs) │    │
│  └──────────────┘  └──────────────┘  └──────────────┘  └──────────────────┘    │
└─────────────────────────────────────────────────────────────────────────────────┘
                                        │
                                        ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                           INFRASTRUCTURE LAYER                                    │
│                                                                                   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐    │
│  │     VPC      │  │  ECS Fargate │  │  EventBridge │  │  Step Functions  │    │
│  │  (Multi-AZ)  │  │  (Compute)   │  │   (Events)   │  │  (Orchestration) │    │
│  └──────────────┘  └──────────────┘  └──────────────┘  └──────────────────┘    │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### 3.2 Component Interaction Matrix

| Component | Communicates With | Protocol | Pattern |
|---|---|---|---|
| Frontend | API Gateway | HTTPS/WSS | Request-Response / Real-time |
| API Gateway | Backend API | HTTPS | Request-Response |
| Backend API | AI Service Layer | gRPC | Request-Response |
| Backend API | Git Analyzer | Async (SQS) | Event-Driven |
| AI Service Layer | Amazon Bedrock | HTTPS | Request-Response (streaming) |
| Git Analyzer | S3 | AWS SDK | Object Storage |
| Modernization Engine | Step Functions | AWS SDK | Orchestration |
| Terraform Generator | S3 | AWS SDK | Object Storage |
| Deployment Engine | AWS APIs | AWS SDK | Provisioning |
| Report Generator | S3 | AWS SDK | Document Storage |
| CI/CD Generator | CodePipeline/GitHub Actions | API | Pipeline Creation |
| Landing Zone | AWS Organizations | AWS SDK | Account Management |

### 3.3 Network Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                         AWS Account (Platform)                         │
│                                                                       │
│  ┌────────────────────────────────────────────────────────────────┐  │
│  │                     VPC (10.0.0.0/16)                           │  │
│  │                                                                  │  │
│  │  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────┐  │  │
│  │  │  Public Subnet    │  │  Public Subnet    │  │ Public Subnet│  │  │
│  │  │  AZ-a (10.0.1/24)│  │  AZ-b (10.0.2/24)│  │ AZ-c (10.0.3)│  │  │
│  │  │  ┌─────────────┐ │  │  ┌─────────────┐ │  │              │  │  │
│  │  │  │     ALB     │ │  │  │     NAT     │ │  │              │  │  │
│  │  │  └─────────────┘ │  │  └─────────────┘ │  │              │  │  │
│  │  └──────────────────┘  └──────────────────┘  └──────────────┘  │  │
│  │                                                                  │  │
│  │  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────┐  │  │
│  │  │ Private Subnet    │  │ Private Subnet    │  │Priv. Subnet  │  │  │
│  │  │ AZ-a (10.0.11/24)│  │ AZ-b (10.0.12/24)│  │AZ-c(10.0.13) │  │  │
│  │  │  ┌─────────────┐ │  │  ┌─────────────┐ │  │┌───────────┐ │  │  │
│  │  │  │ ECS Tasks   │ │  │  │ ECS Tasks   │ │  ││ ECS Tasks │ │  │  │
│  │  │  └─────────────┘ │  │  └─────────────┘ │  │└───────────┘ │  │  │
│  │  └──────────────────┘  └──────────────────┘  └──────────────┘  │  │
│  │                                                                  │  │
│  │  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────┐  │  │
│  │  │  Data Subnet      │  │  Data Subnet      │  │ Data Subnet  │  │  │
│  │  │ AZ-a (10.0.21/24)│  │ AZ-b (10.0.22/24)│  │AZ-c(10.0.23) │  │  │
│  │  │  ┌─────────────┐ │  │  ┌─────────────┐ │  │┌───────────┐ │  │  │
│  │  │  │   Aurora     │ │  │  │   Aurora     │ │  ││  Aurora   │ │  │  │
│  │  │  │  (Primary)   │ │  │  │  (Replica)   │ │  ││ (Replica) │ │  │  │
│  │  │  └─────────────┘ │  │  └─────────────┘ │  │└───────────┘ │  │  │
│  │  └──────────────────┘  └──────────────────┘  └──────────────┘  │  │
│  │                                                                  │  │
│  │  VPC Endpoints: S3, DynamoDB, Bedrock, ECR, CloudWatch, SQS     │  │
│  └────────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 4. Component Architecture

### 4.1 Frontend (React + TypeScript)

#### Purpose
Provides the user interface for interacting with the modernization platform, including project onboarding, assessment visualization, strategy selection, deployment monitoring, and report viewing.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Framework | React 18+ | Component-based, large ecosystem |
| Language | TypeScript 5+ | Type safety, IDE support |
| State Management | Zustand + React Query | Lightweight global state + server state |
| Routing | React Router v6 | Nested routes, lazy loading |
| UI Components | AWS Cloudscape Design System | AWS-native look, accessibility |
| Build Tool | Vite | Fast builds, HMR |
| Testing | Vitest + Playwright | Unit + E2E coverage |
| Hosting | CloudFront + S3 | Global CDN, low latency |

#### Module Structure

```
src/
├── app/
│   ├── routes/
│   └── providers/
├── features/
│   ├── dashboard/           # Overview, project list, metrics
│   ├── assessment/          # Repository input, analysis progress
│   ├── strategy/            # Modernization strategy selection
│   ├── decomposition/       # Service boundary visualization
│   ├── infrastructure/      # Terraform review & customization
│   ├── deployment/          # Deploy progress, logs, rollback
│   ├── pipeline/            # CI/CD pipeline configuration
│   ├── reports/             # Assessment & completion reports
│   └── settings/            # User, team, org settings
├── shared/
│   ├── components/          # Reusable UI components
│   ├── hooks/               # Custom React hooks
│   ├── api/                 # API client (axios + interceptors)
│   ├── types/               # Shared TypeScript interfaces
│   └── utils/               # Helpers, formatters
└── assets/
```

#### Key Features
- **Real-time Progress**: WebSocket connection for live analysis/deployment status
- **Interactive Dependency Graph**: D3.js/React Flow visualization of service dependencies
- **Diff Viewer**: Side-by-side comparison of original vs. modernized code
- **Terraform Plan Viewer**: Rendered infrastructure plan with cost estimates
- **Multi-step Wizard**: Guided modernization workflow with validation at each step

#### API Integration Pattern

```typescript
// API Client with interceptors for auth, retry, and error handling
const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 30000,
});

apiClient.interceptors.request.use(async (config) => {
  const session = await Auth.currentSession();
  config.headers.Authorization = `Bearer ${session.getIdToken().getJwtToken()}`;
  return config;
});

// React Query hook for assessment
export const useAssessment = (projectId: string) => {
  return useQuery({
    queryKey: ['assessment', projectId],
    queryFn: () => apiClient.get(`/api/v1/projects/${projectId}/assessment`),
    refetchInterval: (data) => data?.status === 'IN_PROGRESS' ? 5000 : false,
  });
};
```

---

### 4.2 Backend API (Spring Boot)

#### Purpose
Serves as the central orchestrator and API gateway for all platform operations. Manages project lifecycle, coordinates between services, handles business logic, and provides RESTful endpoints for the frontend.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Framework | Spring Boot 3.2+ | Enterprise-grade, extensive ecosystem |
| Language | Java 21 (LTS) | Virtual threads, pattern matching, records |
| API Style | REST (OpenAPI 3.1) | Standard, well-tooled |
| Persistence | Spring Data JPA + Hibernate 6 | ORM with Aurora PostgreSQL |
| Messaging | Spring Cloud AWS (SQS/SNS) | Async communication |
| Security | Spring Security + OAuth2 | Cognito integration |
| Observability | Micrometer + OpenTelemetry | Metrics, traces, logs |
| Build | Gradle 8+ (Kotlin DSL) | Fast builds, dependency management |

#### Module Structure

```
com.modernizeai.platform/
├── api/
│   ├── controller/          # REST controllers (versioned)
│   ├── dto/                 # Request/Response DTOs
│   ├── mapper/              # MapStruct DTO mappers
│   └── validation/          # Custom validators
├── domain/
│   ├── model/               # JPA entities
│   ├── repository/          # Spring Data repositories
│   ├── service/             # Domain services
│   └── event/               # Domain events
├── application/
│   ├── usecase/             # Application use cases (CQRS)
│   ├── command/             # Write commands
│   ├── query/               # Read queries
│   └── saga/                # Long-running process coordination
├── infrastructure/
│   ├── ai/                  # Bedrock client adapters
│   ├── git/                 # Git provider adapters
│   ├── aws/                 # AWS service clients
│   ├── messaging/           # SQS/EventBridge publishers
│   └── persistence/         # Database configurations
├── config/
│   ├── SecurityConfig.java
│   ├── CacheConfig.java
│   ├── AsyncConfig.java
│   └── ObservabilityConfig.java
└── shared/
    ├── exception/           # Global exception handling
    ├── pagination/          # Pagination utilities
    └── tenant/              # Multi-tenancy context
```

#### Key API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/projects` | Create new modernization project |
| POST | `/api/v1/projects/{id}/assess` | Trigger assessment |
| GET | `/api/v1/projects/{id}/assessment` | Get assessment results |
| POST | `/api/v1/projects/{id}/strategy` | Set modernization strategy |
| POST | `/api/v1/projects/{id}/decompose` | Trigger decomposition |
| GET | `/api/v1/projects/{id}/services` | List identified microservices |
| POST | `/api/v1/projects/{id}/generate-terraform` | Generate IaC |
| POST | `/api/v1/projects/{id}/deploy` | Trigger deployment |
| GET | `/api/v1/projects/{id}/deploy/status` | Deployment status |
| POST | `/api/v1/projects/{id}/generate-pipeline` | Generate CI/CD |
| GET | `/api/v1/projects/{id}/reports` | List reports |
| GET | `/api/v1/projects/{id}/reports/{reportId}` | Download report |

#### Resilience Patterns

```java
@Service
public class AssessmentOrchestrator {

    @CircuitBreaker(name = "aiService", fallbackMethod = "assessmentFallback")
    @Retry(name = "aiService", maxAttempts = 3)
    @TimeLimiter(name = "aiService", timeoutDuration = "60s")
    public Mono<AssessmentResult> triggerAssessment(ProjectId projectId) {
        return gitAnalyzerClient.analyze(projectId)
            .flatMap(codebase -> aiServiceClient.assess(codebase))
            .flatMap(assessment -> persistAndNotify(assessment));
    }
}
```

---

### 4.3 AI Service Layer (Amazon Bedrock)

#### Purpose
Provides the generative AI capabilities that power code analysis, modernization recommendations, code generation, and natural language report generation. Acts as an abstraction layer over Amazon Bedrock, enabling model selection, prompt management, and response processing.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| AI Provider | Amazon Bedrock | Managed, secure, multi-model |
| Primary Model | Anthropic Claude 3.5 Sonnet / Claude 4 | Best code understanding |
| Secondary Model | Amazon Nova Pro | Cost-effective for simpler tasks |
| Embedding Model | Amazon Titan Embeddings V2 | Code similarity search |
| Framework | LangChain4j (Java) | Java-native LLM orchestration |
| Prompt Store | S3 + DynamoDB | Versioned prompt templates |
| Guardrails | Bedrock Guardrails | Content filtering, PII detection |

#### Architecture

```
┌────────────────────────────────────────────────────────────┐
│                    AI Service Layer                          │
│                                                              │
│  ┌────────────┐  ┌────────────────┐  ┌──────────────────┐  │
│  │   Prompt   │  │  Model Router  │  │    Response      │  │
│  │  Manager   │──│  (Cost/Quality │──│    Processor     │  │
│  │            │  │   Optimizer)   │  │                  │  │
│  └────────────┘  └───────┬────────┘  └──────────────────┘  │
│                          │                                   │
│  ┌────────────┐  ┌──────┴────────┐  ┌──────────────────┐  │
│  │  Context   │  │   Bedrock     │  │    Guardrails    │  │
│  │  Builder   │  │   Client      │  │    Engine        │  │
│  │ (RAG/Code) │  │  (Streaming)  │  │                  │  │
│  └────────────┘  └───────────────┘  └──────────────────┘  │
│                                                              │
│  ┌────────────────────────────────────────────────────────┐ │
│  │              Prompt Template Registry                    │ │
│  │  ┌──────┐ ┌──────────┐ ┌─────────┐ ┌──────────────┐  │ │
│  │  │Assess│ │Decompose │ │Generate │ │  Recommend   │  │ │
│  │  │      │ │          │ │  Code   │ │  Strategy    │  │ │
│  │  └──────┘ └──────────┘ └─────────┘ └──────────────┘  │ │
│  └────────────────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────────┘
```

#### Model Selection Strategy

| Task | Model | Reasoning |
|---|---|---|
| Code Analysis & Understanding | Claude 3.5 Sonnet / Claude 4 | Superior code comprehension |
| Architecture Recommendations | Claude 3.5 Sonnet | Complex reasoning needed |
| Terraform Generation | Claude 3.5 Sonnet | Accuracy critical for IaC |
| Summary & Report Writing | Amazon Nova Pro | Cost-effective for text gen |
| Code Embedding / Similarity | Titan Embeddings V2 | Optimized for search |
| Simple Classification | Amazon Nova Lite | Low latency, low cost |

#### Prompt Engineering Patterns

```yaml
# Example: Modernization Assessment Prompt Template
name: "assessment_analysis"
version: "2.1.0"
model: "anthropic.claude-3-5-sonnet-20241022-v2:0"
temperature: 0.1
max_tokens: 8192
system_prompt: |
  You are an expert cloud architect specializing in application modernization.
  Analyze the provided codebase metadata and produce a structured assessment.
  
  Follow the AWS 6R migration strategies:
  - Rehost (Lift and Shift)
  - Replatform (Lift, Tinker, and Shift)
  - Refactor (Re-architect)
  - Repurchase (Replace with SaaS)
  - Retire (Decommission)
  - Retain (Keep as-is)

user_template: |
  ## Codebase Analysis
  
  **Repository**: {{repository_url}}
  **Language**: {{primary_language}}
  **Framework**: {{framework}} {{framework_version}}
  **Lines of Code**: {{loc}}
  
  ### Dependency Analysis
  {{dependency_tree}}
  
  ### Module Structure
  {{module_structure}}
  
  ### Database Schema Summary
  {{db_schema}}
  
  ### Current Deployment Model
  {{deployment_info}}
  
  ---
  
  Produce a JSON assessment with the following structure:
  {{output_schema}}
```

#### Token Budget Management

```java
public class TokenBudgetManager {
    private static final Map<String, Integer> MODEL_CONTEXT_WINDOWS = Map.of(
        "claude-3-5-sonnet", 200_000,
        "claude-4", 200_000,
        "nova-pro", 300_000
    );

    public PromptAllocation allocateTokenBudget(String model, CodebaseContext context) {
        int contextWindow = MODEL_CONTEXT_WINDOWS.get(model);
        int reservedForOutput = 8_192;
        int systemPromptTokens = estimateTokens(context.systemPrompt());
        int availableForInput = contextWindow - reservedForOutput - systemPromptTokens;
        
        // Prioritize: schema > dependencies > code samples > comments
        return new PromptAllocation(availableForInput, context.prioritizedChunks());
    }
}
```

---

### 4.4 Git Analyzer Service

#### Purpose
Clones, indexes, and analyzes source code repositories. Performs static analysis, dependency extraction, framework detection, database schema discovery, and code complexity measurement. Provides structured metadata to the AI Service Layer for intelligent assessment.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Language | Java 21 | Consistent with platform, JGit integration |
| Git Library | JGit | Pure Java Git implementation |
| Static Analysis | PMD, SpotBugs, SonarQube API | Code quality metrics |
| Dependency Parsing | Language-specific parsers | Maven/Gradle/npm/pip/NuGet |
| AST Parsing | Tree-sitter (via JNI) | Multi-language AST |
| Container | ECS Fargate (large memory) | Repository processing needs RAM |

#### Analysis Pipeline

```
┌─────────┐    ┌──────────┐    ┌────────────┐    ┌──────────────┐    ┌─────────┐
│  Clone  │───▶│  Index   │───▶│  Analyze   │───▶│   Enrich     │───▶│  Store  │
│  Repo   │    │  Files   │    │  Structure │    │   Metadata   │    │  (S3)   │
└─────────┘    └──────────┘    └────────────┘    └──────────────┘    └─────────┘
     │              │                │                   │                 │
     ▼              ▼                ▼                   ▼                 ▼
 Credentials   File tree        Framework          API surface       Structured
 (Secrets Mgr) Language stats   detection          DB connections    JSON output
               LOC counts       Dep. graph         Config files      to S3
```

#### Supported Language Analyzers

| Language | Framework Detection | Dependency Parser | Build System |
|---|---|---|---|
| **Java** | Spring Boot, Jakarta EE, Quarkus | Maven (pom.xml), Gradle | Maven, Gradle |
| **.NET** | ASP.NET Core, .NET Framework | NuGet (*.csproj, packages.config) | MSBuild, dotnet CLI |
| **Node.js** | Express, NestJS, Next.js | npm (package.json), yarn | npm, yarn, pnpm |
| **Python** | Django, Flask, FastAPI | pip (requirements.txt), Poetry | pip, Poetry, Conda |
| **PHP** | Laravel, Symfony | Composer (composer.json) | Composer |

#### Output Schema

```json
{
  "repository": {
    "url": "https://github.com/org/bookstore-app",
    "branch": "main",
    "lastCommit": "abc123",
    "analyzedAt": "2026-07-23T10:00:00Z"
  },
  "codebase": {
    "primaryLanguage": "Java",
    "languages": { "Java": 85, "XML": 10, "SQL": 5 },
    "totalLOC": 45000,
    "totalFiles": 320,
    "testCoverage": 67.5
  },
  "framework": {
    "name": "Spring Boot",
    "version": "2.7.14",
    "modules": ["spring-web", "spring-data-jpa", "spring-security"],
    "containerized": false
  },
  "dependencies": {
    "direct": 42,
    "transitive": 187,
    "vulnerabilities": { "critical": 0, "high": 2, "medium": 5 },
    "outdated": 12
  },
  "architecture": {
    "pattern": "Monolithic MVC",
    "layers": ["Controller", "Service", "Repository", "Entity"],
    "entryPoints": ["/api/books", "/api/orders", "/api/users"],
    "databases": [{ "type": "MySQL", "connectionString": "masked" }]
  },
  "complexity": {
    "averageCyclomaticComplexity": 8.3,
    "hotspots": ["OrderService.java", "PaymentProcessor.java"],
    "couplingScore": 0.72,
    "cohesionScore": 0.45
  },
  "serviceCandidates": [
    { "name": "catalog-service", "packages": ["com.bookstore.catalog"], "confidence": 0.92 },
    { "name": "order-service", "packages": ["com.bookstore.order"], "confidence": 0.88 },
    { "name": "user-service", "packages": ["com.bookstore.user"], "confidence": 0.85 }
  ]
}
```

---

### 4.5 Modernization Engine

#### Purpose
Orchestrates the end-to-end modernization workflow using AWS Step Functions. Coordinates between the Git Analyzer, AI Service, Terraform Generator, and Deployment Engine to execute the complete modernization pipeline.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Orchestration | AWS Step Functions | Visual workflow, error handling, retries |
| Coordination | Express Workflows (fast) + Standard (long-running) | Cost vs. duration optimization |
| State | DynamoDB | Step function execution state |
| Notifications | EventBridge + SNS | Real-time status updates |

#### State Machine Definition

```
┌──────────────────────────────────────────────────────────────────────┐
│                    Modernization Workflow (Standard)                    │
│                                                                        │
│  ┌─────────┐     ┌───────────┐     ┌───────────────┐                 │
│  │  START  │────▶│  Validate │────▶│  Clone & Index│                 │
│  └─────────┘     │  Input    │     │  Repository   │                 │
│                  └───────────┘     └───────┬───────┘                 │
│                                            │                          │
│                                            ▼                          │
│                  ┌───────────────────────────────────────┐            │
│                  │         AI Assessment (Parallel)       │            │
│                  │  ┌──────────┐ ┌──────────┐ ┌───────┐ │            │
│                  │  │Code Qual.│ │Dependency│ │Arch.  │ │            │
│                  │  │ Analysis │ │ Analysis │ │Pattern│ │            │
│                  │  └──────────┘ └──────────┘ └───────┘ │            │
│                  └──────────────────┬────────────────────┘            │
│                                     │                                 │
│                                     ▼                                 │
│                  ┌──────────────────────────────┐                     │
│                  │   Strategy Recommendation     │                     │
│                  │   (AI + Rules Engine)         │                     │
│                  └──────────────┬───────────────┘                     │
│                                 │                                      │
│                                 ▼                                      │
│              ┌─────────────────────────────────────┐                  │
│              │  ◆ Human Approval Gate (Choice)      │                  │
│              │    ├── Approved → Continue            │                  │
│              │    ├── Modified → Re-assess           │                  │
│              │    └── Rejected → End                 │                  │
│              └─────────────────┬───────────────────┘                  │
│                                │ (Approved)                            │
│                                ▼                                       │
│                  ┌──────────────────────────────┐                     │
│                  │  Service Decomposition (AI)   │                     │
│                  └──────────────┬───────────────┘                     │
│                                 │                                      │
│                                 ▼                                      │
│              ┌─────────────────────────────────────┐                  │
│              │  Generate Artifacts (Parallel Map)    │                  │
│              │  ┌────────┐ ┌────────┐ ┌──────────┐ │                  │
│              │  │Terraform│ │CI/CD   │ │Dockerfile│ │                  │
│              │  │  Code   │ │Pipeline│ │   Gen    │ │                  │
│              │  └────────┘ └────────┘ └──────────┘ │                  │
│              └─────────────────┬───────────────────┘                  │
│                                │                                      │
│                                ▼                                       │
│              ┌─────────────────────────────────────┐                  │
│              │  ◆ Deploy Approval Gate              │                  │
│              └─────────────────┬───────────────────┘                  │
│                                │ (Approved)                            │
│                                ▼                                       │
│                  ┌──────────────────────────────┐                     │
│                  │   Deploy to AWS               │                     │
│                  │   (Landing Zone Compliant)    │                     │
│                  └──────────────┬───────────────┘                     │
│                                 │                                      │
│                                 ▼                                      │
│                  ┌──────────────────────────────┐                     │
│                  │   Generate Final Report       │                     │
│                  └──────────────┬───────────────┘                     │
│                                 │                                      │
│                                 ▼                                      │
│                           ┌──────────┐                                │
│                           │   END    │                                │
│                           └──────────┘                                │
└──────────────────────────────────────────────────────────────────────┘
```

#### Modernization Strategies

| Strategy | When Applied | Output |
|---|---|---|
| **Rehost** | Stateless apps, containerization-ready | Dockerfile + ECS task definition |
| **Replatform** | DB-heavy apps, managed service candidates | ECS + RDS/Aurora migration |
| **Refactor** | Monoliths with clear domain boundaries | Microservices + per-service infra |
| **Strangler Fig** | Large monoliths, incremental migration | API Gateway + gradual extraction |

---

### 4.6 Terraform Generator

#### Purpose
Generates production-ready Terraform code for all infrastructure components needed by modernized applications. Produces modular, parameterized HCL following AWS best practices and organizational standards.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Template Engine | Mustache/Handlebars (Java) | Logic-less templates, predictable output |
| Validation | `terraform validate` (subprocess) | Syntax correctness verification |
| Cost Estimation | Infracost API | Pre-deployment cost visibility |
| Module Registry | Private S3-backed registry | Reusable org-standard modules |
| Output Format | HCL (Terraform 1.6+) | Industry standard IaC |

#### Generated Module Structure

```
terraform/
├── environments/
│   ├── dev/
│   │   ├── main.tf
│   │   ├── variables.tf
│   │   ├── outputs.tf
│   │   ├── terraform.tfvars
│   │   └── backend.tf
│   ├── staging/
│   └── prod/
├── modules/
│   ├── networking/
│   │   ├── vpc.tf
│   │   ├── subnets.tf
│   │   ├── security_groups.tf
│   │   └── variables.tf
│   ├── ecs-service/
│   │   ├── task_definition.tf
│   │   ├── service.tf
│   │   ├── autoscaling.tf
│   │   ├── load_balancer.tf
│   │   └── variables.tf
│   ├── database/
│   │   ├── aurora.tf
│   │   ├── parameter_group.tf
│   │   └── variables.tf
│   ├── monitoring/
│   │   ├── cloudwatch.tf
│   │   ├── alarms.tf
│   │   └── dashboard.tf
│   └── cicd/
│       ├── codepipeline.tf
│       ├── codebuild.tf
│       └── variables.tf
└── shared/
    ├── providers.tf
    ├── versions.tf
    └── tags.tf
```

#### Generation Rules

```java
public class TerraformGenerationRules {
    
    // Rule: Every ECS service gets autoscaling
    @GenerationRule(trigger = ServiceType.ECS)
    public TerraformBlock generateAutoscaling(ServiceDefinition service) {
        return TerraformBlock.builder()
            .resource("aws_appautoscaling_target", service.name() + "_target")
            .attribute("max_capacity", service.scaling().maxCapacity())
            .attribute("min_capacity", service.scaling().minCapacity())
            .attribute("resource_id", interpolate("service/${cluster}/${service}"))
            .attribute("scalable_dimension", "ecs:service:DesiredCount")
            .build();
    }
    
    // Rule: All databases get multi-AZ in prod
    @GenerationRule(trigger = ResourceType.DATABASE, environment = "prod")
    public TerraformBlock enforceMultiAZ(DatabaseDefinition db) {
        return db.toTerraform().withAttribute("multi_az", true);
    }
}
```

---

### 4.7 AWS Deployment Engine

#### Purpose
Executes the actual deployment of generated Terraform infrastructure and application containers to AWS. Manages the deployment lifecycle including planning, applying, verifying, and rolling back if needed.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Execution | AWS CodeBuild | Isolated Terraform execution environment |
| State Management | S3 + DynamoDB (Terraform backend) | Standard remote state with locking |
| Container Registry | Amazon ECR | Private, secure image storage |
| Deployment Target | ECS Fargate | Serverless containers |
| Verification | Custom health checks + CloudWatch | Post-deploy validation |
| Rollback | Terraform state management | Infrastructure rollback capability |

#### Deployment Pipeline

```
┌────────────┐   ┌────────────┐   ┌────────────┐   ┌────────────┐   ┌────────────┐
│   Plan     │──▶│  Review    │──▶│   Apply    │──▶│  Verify    │──▶│  Complete  │
│ (terraform │   │ (Human or  │   │ (terraform │   │ (Health    │   │ (Notify +  │
│   plan)    │   │  Auto-app) │   │   apply)   │   │  checks)   │   │  Report)   │
└────────────┘   └────────────┘   └────────────┘   └────────────┘   └────────────┘
                                         │                                   │
                                         │ (failure)                          │
                                         ▼                                   │
                                  ┌────────────┐                             │
                                  │  Rollback  │─────────────────────────────┘
                                  │ (terraform │
                                  │  destroy)  │
                                  └────────────┘
```

#### Deployment Environments

| Environment | Purpose | Auto-Deploy | Approval Required |
|---|---|---|---|
| **Dev** | Developer testing | Yes (on PR merge) | No |
| **Staging** | Integration testing | Yes (on main merge) | No |
| **Production** | Live traffic | No | Yes (2 approvers) |

#### Blue-Green Deployment Support

```hcl
# Generated ECS deployment configuration
resource "aws_ecs_service" "app" {
  name            = "${var.service_name}-${var.environment}"
  cluster         = aws_ecs_cluster.main.id
  task_definition = aws_ecs_task_definition.app.arn
  desired_count   = var.desired_count

  deployment_controller {
    type = "CODE_DEPLOY"
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.blue.arn
    container_name   = var.service_name
    container_port   = var.container_port
  }

  network_configuration {
    subnets          = var.private_subnet_ids
    security_groups  = [aws_security_group.ecs_service.id]
    assign_public_ip = false
  }
}
```

---

### 4.8 Report Generator

#### Purpose
Produces comprehensive assessment reports, modernization plans, and completion summaries. Generates both machine-readable (JSON) and human-readable (PDF/HTML) formats suitable for stakeholder communication.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Template Engine | Apache FreeMarker | Mature Java template engine |
| PDF Generation | Apache PDFBox / iText | Professional PDF output |
| Charts | JFreeChart / Highcharts (HTML) | Visualizations in reports |
| Storage | S3 | Durable, versioned storage |
| Format | PDF, HTML, JSON, Markdown | Multiple consumer needs |

#### Report Types

| Report | Audience | Contents |
|---|---|---|
| **Assessment Summary** | Engineering Managers | Risk score, complexity, effort estimate |
| **Technical Deep-Dive** | Architects, Developers | Dependency graphs, code analysis, patterns |
| **Modernization Plan** | Stakeholders | Timeline, milestones, resource needs |
| **Infrastructure Spec** | Platform Engineers | Terraform plan, cost projections, architecture diagram |
| **Deployment Report** | DevOps | Deployment logs, health checks, rollback procedures |
| **Completion Certificate** | Program Managers | Before/after comparison, KPIs achieved |

#### Report Generation Flow

```java
@Service
public class ReportGeneratorService {

    public ReportOutput generateAssessmentReport(ProjectId projectId) {
        // 1. Gather data from all sources
        Assessment assessment = assessmentRepository.findByProject(projectId);
        CodebaseMetadata codebase = gitAnalyzerClient.getMetadata(projectId);
        List<ServiceCandidate> services = decompositionService.getCandidates(projectId);
        
        // 2. Generate AI-powered executive summary
        String executiveSummary = aiService.generateSummary(
            PromptTemplate.EXECUTIVE_SUMMARY, assessment, codebase
        );
        
        // 3. Build report model
        ReportModel model = ReportModel.builder()
            .project(assessment.project())
            .executiveSummary(executiveSummary)
            .riskMatrix(buildRiskMatrix(assessment))
            .dependencyGraph(buildDependencyGraph(codebase))
            .serviceBoundaries(services)
            .effortEstimate(calculateEffort(assessment, services))
            .costProjection(estimateCosts(services))
            .build();
        
        // 4. Render to multiple formats
        byte[] pdf = pdfRenderer.render("assessment-report", model);
        String html = htmlRenderer.render("assessment-report", model);
        String json = jsonSerializer.serialize(model);
        
        // 5. Store and return
        return reportStorage.store(projectId, pdf, html, json);
    }
}
```

---

### 4.9 Landing Zone Module

#### Purpose
Ensures all deployed modernized applications conform to organizational landing zone standards. Manages account vending, network topology, security guardrails, and compliance baselines for target deployment environments.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Account Management | AWS Control Tower | Multi-account governance |
| Guardrails | AWS Service Control Policies | Preventive controls |
| Network | AWS Transit Gateway | Hub-and-spoke connectivity |
| Compliance | AWS Config Rules | Detective controls |
| Baseline | Customizations for Control Tower (CfCT) | Automated account setup |

#### Landing Zone Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    AWS Organization                           │
│                                                               │
│  ┌──────────────────────────────────────────────────────┐   │
│  │                Management Account                      │   │
│  │  ┌──────────┐  ┌───────────┐  ┌────────────────┐    │   │
│  │  │Control   │  │  AWS SSO  │  │ Organizations  │    │   │
│  │  │Tower     │  │           │  │                │    │   │
│  │  └──────────┘  └───────────┘  └────────────────┘    │   │
│  └──────────────────────────────────────────────────────┘   │
│                                                               │
│  ┌──────────────────┐  ┌──────────────────────────────┐    │
│  │  Security OU      │  │  Workloads OU                 │    │
│  │  ┌──────────┐    │  │  ┌────────────────────────┐  │    │
│  │  │Log Archive│    │  │  │  Dev Account            │  │    │
│  │  │  Account  │    │  │  │  (modernized apps)     │  │    │
│  │  └──────────┘    │  │  └────────────────────────┘  │    │
│  │  ┌──────────┐    │  │  ┌────────────────────────┐  │    │
│  │  │  Audit   │    │  │  │  Staging Account        │  │    │
│  │  │  Account │    │  │  │  (modernized apps)     │  │    │
│  │  └──────────┘    │  │  └────────────────────────┘  │    │
│  └──────────────────┘  │  ┌────────────────────────┐  │    │
│                         │  │  Production Account     │  │    │
│  ┌──────────────────┐  │  │  (modernized apps)     │  │    │
│  │  Shared Svcs OU   │  │  └────────────────────────┘  │    │
│  │  ┌──────────┐    │  └──────────────────────────────┘    │
│  │  │  Network │    │                                        │
│  │  │  Account │    │  ┌──────────────────────────────┐    │
│  │  └──────────┘    │  │  Sandbox OU                    │    │
│  │  ┌──────────┐    │  │  (experimentation)            │    │
│  │  │  Shared  │    │  └──────────────────────────────┘    │
│  │  │ Services │    │                                        │
│  │  └──────────┘    │                                        │
│  └──────────────────┘                                        │
└─────────────────────────────────────────────────────────────┘
```

#### Landing Zone Compliance Checks

| Check | Description | Enforcement |
|---|---|---|
| VPC Configuration | CIDR ranges, subnet layout, flow logs | Preventive (SCP) |
| Encryption at Rest | All storage services must use KMS | Detective (Config Rule) |
| Public Access | No S3 public access, no public subnets for data | Preventive (SCP) |
| Tagging | Required tags: Environment, Owner, CostCenter, Project | Detective (Tag Policy) |
| Logging | CloudTrail, VPC Flow Logs, ALB access logs enabled | Preventive (CfCT baseline) |
| IAM | No IAM users, federated access only, role boundaries | Preventive (SCP) |

---

### 4.10 CI/CD Generator

#### Purpose
Generates complete CI/CD pipeline configurations for each modernized microservice. Supports multiple pipeline technologies and produces pipelines that follow organizational standards for testing, security scanning, and deployment.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Primary Pipeline | AWS CodePipeline + CodeBuild | Native AWS integration |
| Alternative | GitHub Actions | GitHub-native workflows |
| Alternative | GitLab CI/CD | GitLab-native workflows |
| Container Build | Docker BuildKit (multi-stage) | Efficient, layered builds |
| Security Scanning | Trivy, Snyk, CodeGuru | Vulnerability detection |
| Artifact Storage | ECR (containers), S3 (archives) | Secure artifact management |

#### Generated Pipeline Stages

```yaml
# Example: Generated GitHub Actions workflow
name: "catalog-service-pipeline"

on:
  push:
    branches: [main]
    paths: ["services/catalog-service/**"]
  pull_request:
    branches: [main]
    paths: ["services/catalog-service/**"]

env:
  AWS_REGION: us-east-1
  ECR_REPOSITORY: modernized-app/catalog-service
  ECS_CLUSTER: modernized-app-cluster
  ECS_SERVICE: catalog-service

jobs:
  build-and-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'corretto'
      - name: Build & Test
        run: ./gradlew build test
      - name: Code Coverage
        run: ./gradlew jacocoTestReport
      - name: Upload Coverage
        uses: codecov/codecov-action@v4

  security-scan:
    needs: build-and-test
    runs-on: ubuntu-latest
    steps:
      - name: SAST Scan
        uses: github/codeql-action/analyze@v3
      - name: Dependency Scan
        run: ./gradlew dependencyCheckAnalyze
      - name: Container Scan
        uses: aquasecurity/trivy-action@master
        with:
          image-ref: ${{ env.ECR_REPOSITORY }}:${{ github.sha }}

  deploy-staging:
    needs: security-scan
    environment: staging
    runs-on: ubuntu-latest
    steps:
      - name: Deploy to ECS (Staging)
        uses: aws-actions/amazon-ecs-deploy-task-definition@v2

  integration-test:
    needs: deploy-staging
    runs-on: ubuntu-latest
    steps:
      - name: Run Integration Tests
        run: ./gradlew integrationTest -Penv=staging

  deploy-production:
    needs: integration-test
    environment: production
    runs-on: ubuntu-latest
    steps:
      - name: Deploy to ECS (Production)
        uses: aws-actions/amazon-ecs-deploy-task-definition@v2
      - name: Verify Deployment
        run: ./scripts/verify-deployment.sh
```

#### Pipeline Templates

| Template | Use Case | Stages |
|---|---|---|
| **Standard** | Typical microservice | Build → Test → Scan → Deploy Staging → Deploy Prod |
| **Fast-Track** | Low-risk services | Build → Test → Deploy (auto) |
| **Compliance** | Regulated workloads | Build → Test → Scan → Audit → Approval → Deploy → Verify |
| **Canary** | High-traffic services | Build → Test → Deploy 10% → Monitor → Deploy 100% |

---

### 4.11 Authentication Module (Amazon Cognito)

#### Purpose
Provides identity management, authentication, and authorization for the platform. Manages user registration, login, MFA, role-based access control, and API authorization tokens.

#### Technology

| Aspect | Choice | Rationale |
|---|---|---|
| Identity Provider | Amazon Cognito User Pools | Managed, scalable, AWS-native |
| Federation | SAML 2.0, OIDC (Azure AD, Okta) | Enterprise SSO support |
| Token Management | Cognito + API Gateway Authorizer | JWT-based stateless auth |
| MFA | TOTP, SMS, Push notification | Security compliance |
| Authorization | RBAC via Cognito Groups + Custom Claims | Fine-grained access |
| Frontend SDK | AWS Amplify Auth | React integration |

#### Authentication Flow

```
┌──────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│  User    │────▶│   Cognito    │────▶│   API        │────▶│   Backend    │
│ (Browser)│     │  Hosted UI / │     │   Gateway    │     │   Service    │
│          │◀────│  Custom UI   │◀────│  (Authorizer)│◀────│              │
└──────────┘     └──────────────┘     └──────────────┘     └──────────────┘
                        │
                        ▼
              ┌──────────────────┐
              │  Corporate IdP   │
              │  (SAML/OIDC)     │
              │  • Azure AD      │
              │  • Okta          │
              │  • Ping Identity │
              └──────────────────┘
```

#### Role-Based Access Control (RBAC)

| Role | Permissions | Cognito Group |
|---|---|---|
| **Platform Admin** | Full access, user management, configuration | `platform-admins` |
| **Architect** | Create projects, approve strategies, deploy | `architects` |
| **Developer** | View projects, run assessments, view reports | `developers` |
| **Viewer** | Read-only access to projects and reports | `viewers` |
| **Service Account** | API-only access for automation | `service-accounts` |

#### Token Structure

```json
{
  "sub": "user-uuid",
  "cognito:groups": ["architects"],
  "custom:tenant_id": "tenant-123",
  "custom:org_id": "org-456",
  "email": "architect@company.com",
  "token_use": "access",
  "scope": "openid profile email",
  "exp": 1721750400,
  "iat": 1721746800,
  "iss": "https://cognito-idp.us-east-1.amazonaws.com/us-east-1_xxxxx"
}
```

---

## 5. Data Flow

### 5.1 End-to-End Flow: Repository URL → Deployed Microservices

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        COMPLETE DATA FLOW                                     │
│                                                                               │
│  PHASE 1: INPUT & ANALYSIS                                                   │
│  ─────────────────────────                                                   │
│  ┌────────┐    ┌──────────────┐    ┌──────────────────────────────────────┐ │
│  │ User   │───▶│ Frontend     │───▶│ Backend API                          │ │
│  │ Input: │    │ • Repo URL   │    │ • Validate input                     │ │
│  │ Repo   │    │ • Branch     │    │ • Create Project entity              │ │
│  │ URL    │    │ • Language   │    │ • Enqueue analysis job               │ │
│  └────────┘    │ • Options    │    │ • Return project ID + WebSocket URL  │ │
│                └──────────────┘    └──────────────────────────────────────┘ │
│                                                    │                         │
│                                                    ▼                         │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ Git Analyzer Service                                                    │  │
│  │ 1. Fetch credentials from Secrets Manager                              │  │
│  │ 2. Clone repository (shallow clone for performance)                    │  │
│  │ 3. Detect primary language and framework                               │  │
│  │ 4. Parse build files (pom.xml, build.gradle, package.json, etc.)      │  │
│  │ 5. Build dependency graph (direct + transitive)                        │  │
│  │ 6. Parse source code AST (Tree-sitter)                                │  │
│  │ 7. Identify entry points, APIs, and database connections               │  │
│  │ 8. Calculate complexity metrics                                        │  │
│  │ 9. Store analysis artifacts to S3                                      │  │
│  │ 10. Publish "AnalysisComplete" event to EventBridge                   │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                    │                         │
│                                                    ▼                         │
│  PHASE 2: AI ASSESSMENT                                                      │
│  ──────────────────────                                                      │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ AI Service Layer (Amazon Bedrock - Claude)                             │  │
│  │ 1. Receive codebase metadata from Git Analyzer                        │  │
│  │ 2. Build context window (prioritized code chunks)                     │  │
│  │ 3. Execute assessment prompt (strategy recommendation)                │  │
│  │ 4. Execute decomposition prompt (service boundary identification)     │  │
│  │ 5. Execute risk analysis prompt (breaking changes, data migration)    │  │
│  │ 6. Parse structured JSON responses                                    │  │
│  │ 7. Validate recommendations against rules engine                      │  │
│  │ 8. Store assessment results to Aurora                                 │  │
│  │ 9. Publish "AssessmentComplete" event                                 │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                    │                         │
│                                                    ▼                         │
│  PHASE 3: HUMAN REVIEW & APPROVAL                                           │
│  ────────────────────────────────                                           │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ Frontend (Strategy Review)                                             │  │
│  │ • Display recommended strategy (e.g., "Refactor to Microservices")    │  │
│  │ • Show identified service boundaries with confidence scores           │  │
│  │ • Interactive dependency graph for validation                         │  │
│  │ • Allow overrides (merge/split services, change strategy)             │  │
│  │ • User approves or modifies the plan                                  │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                    │                         │
│                                                    ▼                         │
│  PHASE 4: ARTIFACT GENERATION                                                │
│  ────────────────────────────                                                │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ Parallel Generation (Step Functions Map State)                         │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │ Terraform Generator                                              │  │  │
│  │  │ • VPC + Networking (subnets, security groups, ALB)              │  │  │
│  │  │ • ECS Cluster + Services (per microservice)                     │  │  │
│  │  │ • Aurora/RDS (per-service databases)                            │  │  │
│  │  │ • S3 Buckets, SQS Queues (inter-service communication)         │  │  │
│  │  │ • CloudWatch Dashboards + Alarms                                │  │  │
│  │  │ • IAM Roles (least-privilege per service)                       │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │ CI/CD Generator                                                  │  │  │
│  │  │ • Pipeline per microservice                                     │  │  │
│  │  │ • Build + Test + Scan + Deploy stages                           │  │  │
│  │  │ • Environment-specific configurations                           │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                        │  │
│  │  ┌─────────────────────────────────────────────────────────────────┐  │  │
│  │  │ Dockerfile Generator                                             │  │  │
│  │  │ • Multi-stage Dockerfiles per service                           │  │  │
│  │  │ • Optimized base images (distroless/alpine)                     │  │  │
│  │  │ • Security scanning integration                                 │  │  │
│  │  └─────────────────────────────────────────────────────────────────┘  │  │
│  │                                                                        │  │
│  │  All artifacts committed to Git repository (GitOps)                   │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                    │                         │
│                                                    ▼                         │
│  PHASE 5: DEPLOYMENT                                                         │
│  ───────────────────                                                         │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ Deployment Engine                                                      │  │
│  │ 1. Validate Landing Zone compliance                                   │  │
│  │ 2. Initialize Terraform backend (S3 + DynamoDB lock)                  │  │
│  │ 3. Execute `terraform plan` → display changes for approval            │  │
│  │ 4. Execute `terraform apply` (automated or gated)                     │  │
│  │ 5. Build Docker images → push to ECR                                  │  │
│  │ 6. Deploy ECS task definitions                                        │  │
│  │ 7. Run health checks on all endpoints                                 │  │
│  │ 8. Execute smoke tests                                                │  │
│  │ 9. Enable monitoring and alerting                                     │  │
│  │ 10. Publish "DeploymentComplete" event                                │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                    │                         │
│                                                    ▼                         │
│  PHASE 6: REPORTING & HANDOFF                                                │
│  ────────────────────────────                                                │
│  ┌───────────────────────────────────────────────────────────────────────┐  │
│  │ Report Generator                                                       │  │
│  │ • Assessment Summary (PDF)                                            │  │
│  │ • Architecture Decision Records (ADRs)                                │  │
│  │ • Infrastructure Documentation                                        │  │
│  │ • Runbook & Operations Guide                                          │  │
│  │ • Cost Projection Report                                              │  │
│  │ • Migration Completion Certificate                                    │  │
│  └───────────────────────────────────────────────────────────────────────┘  │
│                                                                               │
│  OUTPUT: Fully deployed, monitored microservices on ECS with CI/CD           │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 5.2 Data Flow: Event Timeline

| Time | Event | Source | Data | Destination |
|---|---|---|---|---|
| T+0s | Project Created | Backend API | Project config | Aurora |
| T+1s | Analysis Queued | Backend API | Job message | SQS |
| T+5s | Clone Started | Git Analyzer | Progress event | EventBridge |
| T+30s | Clone Complete | Git Analyzer | Repo metadata | S3 |
| T+60s | Analysis Complete | Git Analyzer | Full analysis JSON | S3 + EventBridge |
| T+65s | Assessment Started | AI Service | Assessment request | Bedrock |
| T+120s | Assessment Complete | AI Service | Strategy + services | Aurora + EventBridge |
| T+varies | Human Approval | Frontend | Approved plan | Backend API |
| T+varies | Generation Started | Step Functions | Parallel tasks | Multiple services |
| T+varies | Terraform Generated | Terraform Gen | HCL code | S3 + Git |
| T+varies | Pipeline Generated | CI/CD Gen | Workflow YAML | Git |
| T+varies | Deployment Started | Deploy Engine | Terraform plan | AWS APIs |
| T+varies | Deployment Complete | Deploy Engine | Resource ARNs | Aurora + EventBridge |
| T+varies | Reports Generated | Report Gen | PDF/HTML | S3 |

---

## 6. Technology Stack

### 6.1 Complete Technology Matrix

#### Application Layer

| Category | Technology | Version | Purpose |
|---|---|---|---|
| **Frontend** | React | 18.3+ | UI framework |
| | TypeScript | 5.4+ | Type-safe JavaScript |
| | Vite | 5+ | Build tooling |
| | AWS Cloudscape | 3.x | UI component library |
| | React Query | 5.x | Server state management |
| | Zustand | 4.x | Client state management |
| | React Flow | 11.x | Graph/flow visualization |
| | D3.js | 7.x | Custom visualizations |
| | Monaco Editor | Latest | Code/Terraform editor |
| **Backend** | Spring Boot | 3.2+ | Application framework |
| | Java | 21 (LTS) | Programming language |
| | Spring Security | 6.x | Authentication/Authorization |
| | Spring Data JPA | 3.x | Data access |
| | Spring Cloud AWS | 3.x | AWS integration |
| | Resilience4j | 2.x | Circuit breakers, retries |
| | MapStruct | 1.5+ | Object mapping |
| | LangChain4j | 0.35+ | LLM orchestration |
| | Gradle | 8.x | Build system |
| **AI/ML** | Amazon Bedrock | Latest | Managed AI service |
| | Claude 3.5 Sonnet / Claude 4 | Latest | Code analysis, generation |
| | Amazon Nova Pro | Latest | Text generation |
| | Titan Embeddings V2 | Latest | Vector embeddings |
| | Bedrock Guardrails | Latest | AI safety |

#### AWS Services

| Category | Service | Purpose |
|---|---|---|
| **Compute** | ECS Fargate | Container hosting (platform + generated apps) |
| | Lambda | Event processing, lightweight functions |
| | CodeBuild | CI/CD build environments, Terraform execution |
| **Storage** | S3 | Artifacts, Terraform state, reports, static hosting |
| | ECR | Docker image registry |
| | EFS | Shared file system (Git working dirs) |
| **Database** | Aurora PostgreSQL | Primary relational database |
| | DynamoDB | Session state, job tracking, Terraform locks |
| | ElastiCache (Redis) | Caching, rate limiting |
| **Networking** | VPC | Network isolation |
| | ALB | Load balancing |
| | CloudFront | CDN for frontend |
| | API Gateway | API management, WebSocket |
| | Route 53 | DNS management |
| **Security** | Cognito | Identity & authentication |
| | KMS | Encryption key management |
| | Secrets Manager | Credentials storage |
| | WAF | Web application firewall |
| | Security Hub | Security posture dashboard |
| | GuardDuty | Threat detection |
| **Integration** | EventBridge | Event bus |
| | SQS | Message queues |
| | SNS | Notifications |
| | Step Functions | Workflow orchestration |
| **Observability** | CloudWatch | Logs, metrics, alarms |
| | X-Ray | Distributed tracing |
| | CloudTrail | Audit logging |
| **AI** | Bedrock | Foundation model access |
| | Bedrock Knowledge Bases | RAG for documentation |
| **DevOps** | CodePipeline | CI/CD orchestration |
| | CodeBuild | Build and test |
| | CodeDeploy | Blue/green deployments |

#### Development Tools

| Category | Tool | Purpose |
|---|---|---|
| **IaC** | Terraform | Infrastructure provisioning |
| | Terraform Cloud/S3 Backend | State management |
| **Testing** | JUnit 5 | Java unit testing |
| | Testcontainers | Integration testing |
| | Playwright | E2E testing |
| | Vitest | Frontend unit testing |
| | LocalStack | AWS service mocking |
| **Quality** | SonarQube | Code quality |
| | PMD | Static analysis |
| | Trivy | Container security |
| | OWASP Dependency-Check | Vulnerability scanning |
| **Documentation** | OpenAPI 3.1 | API specification |
| | AsyncAPI | Event documentation |
| | ADR (Architecture Decision Records) | Design decisions |

---

## 7. Security Architecture

### 7.1 Security Overview

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          SECURITY LAYERS                                      │
│                                                                               │
│  Layer 1: EDGE PROTECTION                                                    │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │  CloudFront (TLS 1.3) → WAF (OWASP Top 10 + Rate Limiting + Bot Mgmt) ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                                                                               │
│  Layer 2: IDENTITY & ACCESS                                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │  Cognito (MFA + Federation) → API Gateway Authorizer → RBAC             ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                                                                               │
│  Layer 3: NETWORK ISOLATION                                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │  VPC → Private Subnets → Security Groups → NACLs → VPC Endpoints       ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                                                                               │
│  Layer 4: DATA PROTECTION                                                    │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │  KMS Encryption (at-rest) → TLS 1.3 (in-transit) → Field-level encrypt ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                                                                               │
│  Layer 5: DETECTION & RESPONSE                                               │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │  GuardDuty → Security Hub → Config Rules → CloudTrail → EventBridge    ││
│  └─────────────────────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────────────────────┘
```

### 7.2 IAM Architecture

#### Service Roles (Least Privilege)

| Service | IAM Role | Permissions |
|---|---|---|
| Backend API | `modernize-backend-role` | Aurora RW, S3 artifacts RW, SQS publish, EventBridge put |
| Git Analyzer | `modernize-git-analyzer-role` | S3 repos RW, Secrets Manager read, EFS access |
| AI Service | `modernize-ai-service-role` | Bedrock InvokeModel, S3 prompts read |
| Terraform Generator | `modernize-tf-gen-role` | S3 terraform RW |
| Deployment Engine | `modernize-deploy-role` | AssumeRole to target accounts, CodeBuild, ECR |
| Report Generator | `modernize-report-gen-role` | S3 reports RW, Aurora read |
| Step Functions | `modernize-sfn-role` | Lambda invoke, ECS run task, SQS send |

#### Cross-Account Deployment Model

```
┌──────────────────┐         ┌───────────────────────┐
│  Platform Account │         │  Target Account (Dev)  │
│                    │         │                         │
│  Deploy Engine    │──AssumeRole──▶ DeploymentRole    │
│  Role             │         │  (scoped to specific   │
│                    │         │   resources)            │
└──────────────────┘         └───────────────────────┘
```

#### IAM Policy Example (Deployment Engine)

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "AssumeTargetAccountRole",
      "Effect": "Allow",
      "Action": "sts:AssumeRole",
      "Resource": "arn:aws:iam::*:role/ModernizeAI-DeploymentRole",
      "Condition": {
        "StringEquals": {
          "aws:ResourceTag/ManagedBy": "ModernizeAI"
        }
      }
    },
    {
      "Sid": "ManageTerraformState",
      "Effect": "Allow",
      "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
      "Resource": "arn:aws:s3:::modernize-tf-state-*/*"
    },
    {
      "Sid": "TerraformStateLocking",
      "Effect": "Allow",
      "Action": ["dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:DeleteItem"],
      "Resource": "arn:aws:dynamodb:*:*:table/modernize-tf-locks"
    }
  ]
}
```

### 7.3 Encryption Strategy

| Data Type | At Rest | In Transit | Key Management |
|---|---|---|---|
| Customer source code | S3 SSE-KMS (CMK) | TLS 1.3 | Per-tenant KMS key |
| Assessment data | Aurora encryption (KMS) | TLS 1.3 | Shared platform CMK |
| Generated Terraform | S3 SSE-KMS (CMK) | TLS 1.3 | Per-tenant KMS key |
| User credentials | Cognito managed | TLS 1.3 | AWS managed |
| Git credentials | Secrets Manager (KMS) | TLS 1.3 | Platform CMK |
| API tokens | DynamoDB encryption | TLS 1.3 | Platform CMK |
| Reports (PDF) | S3 SSE-KMS (CMK) | TLS 1.3 (signed URLs) | Per-tenant KMS key |

### 7.4 Secrets Management

```
┌─────────────────────────────────────────────────────────┐
│                 Secrets Management Flow                    │
│                                                           │
│  ┌──────────────┐    ┌───────────────────┐              │
│  │  Application │───▶│  AWS Secrets       │              │
│  │  (ECS Task)  │    │  Manager           │              │
│  │              │◀───│  + Rotation Lambda │              │
│  └──────────────┘    └─────────┬─────────┘              │
│                                │                         │
│  Secret Types:                 │                         │
│  • Git OAuth tokens     ◀──────┤                         │
│  • Database credentials ◀──────┤                         │
│  • API keys             ◀──────┤                         │
│  • Encryption keys      ◀──────┘                         │
│                                                           │
│  Rotation Schedule:                                      │
│  • Git tokens: 90 days                                   │
│  • DB credentials: 30 days                               │
│  • API keys: 180 days                                    │
└─────────────────────────────────────────────────────────┘
```

### 7.5 Security Controls for AI/Bedrock

| Control | Implementation | Purpose |
|---|---|---|
| Input Sanitization | Strip secrets, PII before sending to Bedrock | Prevent data leakage |
| Guardrails | Bedrock Guardrails (deny list, topic filters) | Prevent misuse |
| Output Validation | JSON schema validation on all AI responses | Ensure structured output |
| Audit Logging | Log all Bedrock invocations (without prompts) | Compliance |
| Token Limits | Enforce per-tenant token budgets | Cost control |
| Data Residency | Use regional Bedrock endpoints | Compliance |

---

## 8. Deployment Architecture

### 8.1 Platform Self-Deployment

The platform itself is deployed using the same infrastructure-as-code principles it generates for customers.

#### Deployment Topology

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    Platform Deployment Architecture                            │
│                                                                               │
│  ┌──────────────────────┐  ┌──────────────────────────────────────────────┐ │
│  │     CloudFront       │  │              Route 53                         │ │
│  │  (Static Assets)     │  │  modernize.platform.example.com              │ │
│  └──────────┬───────────┘  └────────────────────┬─────────────────────────┘ │
│             │                                    │                            │
│             ▼                                    ▼                            │
│  ┌──────────────────────┐  ┌──────────────────────────────────────────────┐ │
│  │     S3 Bucket        │  │         Application Load Balancer             │ │
│  │  (React SPA Build)   │  │  (HTTPS:443 → Target Groups)                 │ │
│  └──────────────────────┘  └────────────────────┬─────────────────────────┘ │
│                                                   │                           │
│                              ┌────────────────────┼────────────────────┐     │
│                              │                    │                    │     │
│                              ▼                    ▼                    ▼     │
│  ┌────────────────────────────────────────────────────────────────────────┐ │
│  │                     ECS Cluster (Fargate)                               │ │
│  │                                                                          │ │
│  │  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐                 │ │
│  │  │ Backend API  │  │  AI Service  │  │ Git Analyzer │                 │ │
│  │  │ (3 tasks)    │  │  (2 tasks)   │  │ (2 tasks)    │                 │ │
│  │  │ CPU: 1024    │  │ CPU: 2048    │  │ CPU: 2048    │                 │ │
│  │  │ Mem: 2048    │  │ Mem: 4096    │  │ Mem: 8192    │                 │ │
│  │  └──────────────┘  └──────────────┘  └──────────────┘                 │ │
│  │                                                                          │ │
│  │  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐                 │ │
│  │  │  Terraform   │  │  Deployment  │  │   Report     │                 │ │
│  │  │  Generator   │  │   Engine     │  │  Generator   │                 │ │
│  │  │  (1 task)    │  │  (1 task)    │  │  (1 task)    │                 │ │
│  │  │ CPU: 1024    │  │ CPU: 2048    │  │ CPU: 512     │                 │ │
│  │  │ Mem: 2048    │  │ Mem: 4096    │  │ Mem: 1024    │                 │ │
│  │  └──────────────┘  └──────────────┘  └──────────────┘                 │ │
│  └────────────────────────────────────────────────────────────────────────┘ │
│                                                                               │
│  ┌────────────────────────────────────────────────────────────────────────┐ │
│  │                        Data Tier                                         │ │
│  │  ┌──────────────────┐  ┌──────────────┐  ┌──────────────────────┐    │ │
│  │  │ Aurora PostgreSQL │  │ ElastiCache  │  │   S3 Buckets         │    │ │
│  │  │ (Writer + 2 Read)│  │ Redis (2-node│  │ • artifacts          │    │ │
│  │  │  r6g.large       │  │  cluster)    │  │ • terraform-state    │    │ │
│  │  │                  │  │ cache.r6g.lg │  │ • reports            │    │ │
│  │  └──────────────────┘  └──────────────┘  │ • frontend-assets    │    │ │
│  │                                           └──────────────────────┘    │ │
│  └────────────────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 8.2 Environment Strategy

| Environment | Purpose | Infrastructure | Data |
|---|---|---|---|
| **Development** | Developer testing, feature branches | Minimal (single-AZ, t3 instances) | Synthetic data |
| **Staging** | Integration testing, pre-release | Production-like (multi-AZ, scaled down) | Anonymized prod data |
| **Production** | Live platform | Full HA (multi-AZ, autoscaling) | Real customer data |
| **DR (Passive)** | Disaster recovery | Aurora cross-region replica, S3 CRR | Replicated data |

### 8.3 CI/CD for the Platform Itself

```yaml
# Platform deployment pipeline
Pipeline:
  Source:
    - GitHub (main branch)
    - Trigger: PR merge to main

  Build:
    - Run unit tests (JUnit 5)
    - Run integration tests (Testcontainers + LocalStack)
    - Build Docker images (multi-stage)
    - Push to ECR
    - Run security scans (Trivy)

  Deploy-Staging:
    - Terraform plan (staging)
    - Terraform apply (auto-approve)
    - ECS service update (rolling)
    - Run E2E tests (Playwright)
    - Run load tests (k6)

  Deploy-Production:
    - Terraform plan (production)
    - Manual approval (2 required)
    - Terraform apply
    - ECS service update (blue/green via CodeDeploy)
    - Canary analysis (10% → 50% → 100%)
    - Post-deploy health checks
    - Notification (Slack/Teams)
```

### 8.4 Auto-Scaling Configuration

| Service | Metric | Scale-Out | Scale-In | Min | Max |
|---|---|---|---|---|---|
| Backend API | CPU > 60% | +2 tasks | CPU < 30% | 3 | 20 |
| AI Service | Queue depth > 10 | +1 task | Queue empty | 2 | 10 |
| Git Analyzer | Queue depth > 5 | +1 task | Queue empty | 2 | 8 |
| Terraform Generator | Active jobs > 3 | +1 task | No jobs | 1 | 5 |
| Deployment Engine | Active deployments > 2 | +1 task | No deployments | 1 | 4 |

---

## 9. Integration Points

### 9.1 Source Code Management Integrations

#### GitHub

| Integration | Method | Scope |
|---|---|---|
| Repository Clone | GitHub App (installation token) | Read access to repos |
| Webhook Events | GitHub Webhooks → API Gateway | Push, PR events |
| PR Comments | GitHub REST API | Write comments on PRs |
| Actions Workflows | Commit to `.github/workflows/` | CI/CD generation |
| Branch Protection | GitHub REST API | Enforce review policies |

#### GitLab

| Integration | Method | Scope |
|---|---|---|
| Repository Clone | Project Access Token | Read access to repos |
| Webhook Events | GitLab Webhooks → API Gateway | Push, MR events |
| MR Comments | GitLab REST API | Write comments on MRs |
| CI/CD Pipelines | Commit to `.gitlab-ci.yml` | CI/CD generation |

#### Bitbucket

| Integration | Method | Scope |
|---|---|---|
| Repository Clone | App Password / OAuth 2.0 | Read access to repos |
| Webhook Events | Bitbucket Webhooks | Push, PR events |
| PR Comments | Bitbucket REST API | Write comments on PRs |
| Pipelines | Commit to `bitbucket-pipelines.yml` | CI/CD generation |

#### Authentication Flow (GitHub App Example)

```
┌──────────┐     ┌───────────────┐     ┌──────────────┐     ┌──────────┐
│  User    │────▶│  ModernizeAI  │────▶│  GitHub App  │────▶│  GitHub  │
│          │     │  (OAuth flow) │     │  Install     │     │   API    │
│          │◀────│               │◀────│  (Token)     │◀────│          │
└──────────┘     └───────────────┘     └──────────────┘     └──────────┘

Installation Token Lifecycle:
1. User installs GitHub App on their org/repos
2. Platform receives installation_id
3. Platform generates short-lived installation token (1 hour)
4. Token used for API calls and repo clone
5. Token auto-refreshed before expiry
```

### 9.2 AWS Service Integrations

#### Amazon Bedrock Integration

```java
@Configuration
public class BedrockConfig {

    @Bean
    public BedrockRuntimeAsyncClient bedrockClient() {
        return BedrockRuntimeAsyncClient.builder()
            .region(Region.US_EAST_1)
            .credentialsProvider(DefaultCredentialsProvider.create())
            .overrideConfiguration(ClientOverrideConfiguration.builder()
                .apiCallTimeout(Duration.ofSeconds(120))
                .retryPolicy(RetryPolicy.builder()
                    .numRetries(3)
                    .backoffStrategy(BackoffStrategy.exponentialDelay(
                        Duration.ofMillis(500), Duration.ofSeconds(10)))
                    .build())
                .build())
            .build();
    }
}

// Streaming invocation for real-time UI updates
public Flux<String> streamAssessment(AssessmentRequest request) {
    InvokeModelWithResponseStreamRequest streamRequest = InvokeModelWithResponseStreamRequest.builder()
        .modelId("anthropic.claude-3-5-sonnet-20241022-v2:0")
        .body(SdkBytes.fromUtf8String(buildPrompt(request)))
        .contentType("application/json")
        .build();

    return Flux.create(sink -> {
        bedrockClient.invokeModelWithResponseStream(streamRequest,
            ResponseStreamHandler.builder()
                .onChunk(chunk -> sink.next(chunk.bytes().asUtf8String()))
                .onComplete(() -> sink.complete())
                .onError(sink::error)
                .build());
    });
}
```

#### Step Functions Integration

```json
{
  "Comment": "Modernization Workflow Orchestration",
  "StartAt": "ValidateInput",
  "States": {
    "ValidateInput": {
      "Type": "Task",
      "Resource": "arn:aws:lambda:us-east-1:123456789:function:validate-input",
      "Next": "CloneRepository",
      "Catch": [{ "ErrorEquals": ["ValidationError"], "Next": "FailState" }]
    },
    "CloneRepository": {
      "Type": "Task",
      "Resource": "arn:aws:states:::ecs:runTask.sync",
      "Parameters": {
        "Cluster": "${EcsCluster}",
        "TaskDefinition": "${GitAnalyzerTaskDef}",
        "Overrides": {
          "ContainerOverrides": [{
            "Name": "git-analyzer",
            "Environment": [
              { "Name": "REPO_URL", "Value.$": "$.repositoryUrl" },
              { "Name": "PROJECT_ID", "Value.$": "$.projectId" }
            ]
          }]
        }
      },
      "Next": "AIAssessment",
      "TimeoutSeconds": 600,
      "Retry": [{ "ErrorEquals": ["States.TaskFailed"], "MaxAttempts": 2 }]
    },
    "AIAssessment": {
      "Type": "Parallel",
      "Branches": [
        { "StartAt": "CodeQualityAnalysis", "States": { "..." : {} } },
        { "StartAt": "DependencyAnalysis", "States": { "..." : {} } },
        { "StartAt": "ArchitecturePatternDetection", "States": { "..." : {} } }
      ],
      "Next": "StrategyRecommendation"
    }
  }
}
```

### 9.3 Integration Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         INTEGRATION LANDSCAPE                                 │
│                                                                               │
│  ┌─────────────────────────────────────────────────────┐                     │
│  │              Source Code Providers                    │                     │
│  │  ┌────────┐  ┌────────┐  ┌──────────┐  ┌────────┐ │                     │
│  │  │ GitHub │  │ GitLab │  │Bitbucket │  │  AWS   │ │                     │
│  │  │        │  │        │  │          │  │CodeCmit│ │                     │
│  │  └───┬────┘  └───┬────┘  └────┬─────┘  └───┬────┘ │                     │
│  └──────┼────────────┼───────────┼─────────────┼──────┘                     │
│         │            │           │             │                              │
│         └────────────┴─────┬─────┴─────────────┘                             │
│                            │                                                  │
│                            ▼                                                  │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │                      ModernizeAI Platform                                ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                            │                                                  │
│         ┌──────────────────┼──────────────────────┐                          │
│         │                  │                      │                          │
│         ▼                  ▼                      ▼                          │
│  ┌─────────────┐  ┌──────────────┐  ┌──────────────────────────────────┐   │
│  │  AI Models  │  │ AWS Services │  │   Notification Channels          │   │
│  │             │  │              │  │                                    │   │
│  │ • Claude    │  │ • ECS        │  │ • Slack (webhook)                │   │
│  │ • Nova     │  │ • Aurora     │  │ • Microsoft Teams (webhook)      │   │
│  │ • Titan    │  │ • S3         │  │ • Email (SES)                    │   │
│  │            │  │ • CodeBuild  │  │ • PagerDuty (incidents)          │   │
│  │            │  │ • ECR        │  │                                    │   │
│  │            │  │ • Route 53   │  │                                    │   │
│  └─────────────┘  └──────────────┘  └──────────────────────────────────┘   │
│                                                                               │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │                    External Integrations                                  ││
│  │  ┌────────────┐  ┌──────────────┐  ┌─────────────┐  ┌──────────────┐  ││
│  │  │ Infracost  │  │  SonarQube   │  │   Jira      │  │  Confluence  │  ││
│  │  │(Cost Est.) │  │(Code Quality)│  │ (Tracking)  │  │   (Docs)     │  ││
│  │  └────────────┘  └──────────────┘  └─────────────┘  └──────────────┘  ││
│  └─────────────────────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 10. Scalability & Performance

### 10.1 Multi-Tenant Architecture

#### Tenant Isolation Model

```
┌─────────────────────────────────────────────────────────────────┐
│                    Multi-Tenancy Design                           │
│                                                                   │
│  SHARED COMPUTE (Cost-efficient)                                 │
│  ┌─────────────────────────────────────────────────────────────┐│
│  │  ECS Cluster (shared)                                        ││
│  │  ┌────────────┐  ┌────────────┐  ┌────────────┐            ││
│  │  │  Task A    │  │  Task B    │  │  Task C    │            ││
│  │  │ Tenant-123 │  │ Tenant-456 │  │ Tenant-789 │            ││
│  │  │ (Request   │  │ (Request   │  │ (Request   │            ││
│  │  │  Context)  │  │  Context)  │  │  Context)  │            ││
│  │  └────────────┘  └────────────┘  └────────────┘            ││
│  └─────────────────────────────────────────────────────────────┘│
│                                                                   │
│  ISOLATED DATA (Security)                                        │
│  ┌─────────────────────────────────────────────────────────────┐│
│  │  Aurora PostgreSQL (Row-Level Security)                       ││
│  │  ┌────────────────────────────────────────────────────┐     ││
│  │  │ SELECT * FROM projects WHERE tenant_id = :current  │     ││
│  │  └────────────────────────────────────────────────────┘     ││
│  │                                                               ││
│  │  S3 (Prefix-based isolation)                                  ││
│  │  ┌────────────────────────────────────────────────────┐     ││
│  │  │ s3://artifacts/tenant-123/project-abc/...          │     ││
│  │  │ s3://artifacts/tenant-456/project-def/...          │     ││
│  │  └────────────────────────────────────────────────────┘     ││
│  │                                                               ││
│  │  KMS (Per-tenant encryption keys)                             ││
│  │  ┌────────────────────────────────────────────────────┐     ││
│  │  │ Key: arn:aws:kms:...:key/tenant-123-key            │     ││
│  │  │ Key: arn:aws:kms:...:key/tenant-456-key            │     ││
│  │  └────────────────────────────────────────────────────┘     ││
│  └─────────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────────┘
```

#### Tenant Context Propagation

```java
@Component
public class TenantContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                     HttpServletResponse response, 
                                     FilterChain filterChain) {
        String tenantId = extractTenantId(request); // From JWT custom claim
        TenantContext.setCurrentTenant(tenantId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}

// Hibernate filter for automatic tenant scoping
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = String.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
@Entity
public class Project {
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;
    // ...
}
```

### 10.2 Concurrent Assessment Design

#### Queue-Based Processing

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                    Concurrent Assessment Architecture                          │
│                                                                               │
│  ┌──────────┐    ┌──────────────────────────────────────────────────────┐   │
│  │ Request  │───▶│              SQS FIFO Queue                           │   │
│  │ Ingress  │    │  (MessageGroupId = tenantId for fairness)             │   │
│  └──────────┘    └──────────────────────┬───────────────────────────────┘   │
│                                          │                                    │
│                    ┌─────────────────────┼─────────────────────┐             │
│                    │                     │                     │             │
│                    ▼                     ▼                     ▼             │
│  ┌──────────────────────┐ ┌──────────────────────┐ ┌───────────────────┐   │
│  │  Worker Pool (ECS)    │ │  Worker Pool (ECS)    │ │ Worker Pool (ECS) │   │
│  │  Git Analyzer × N     │ │  AI Assessor × N      │ │ TF Generator × N  │   │
│  │                        │ │                        │ │                   │   │
│  │  Autoscale:           │ │  Autoscale:           │ │  Autoscale:       │   │
│  │  Queue Depth > 5     │ │  Queue Depth > 3     │ │  Queue Depth > 3 │   │
│  │  → Scale Up          │ │  → Scale Up          │ │  → Scale Up      │   │
│  └──────────────────────┘ └──────────────────────┘ └───────────────────┘   │
│                                                                               │
│  Fairness Guarantees:                                                        │
│  • Per-tenant rate limiting (Token Bucket via Redis)                         │
│  • FIFO MessageGroupId prevents single tenant monopolization                 │
│  • Priority queue for paid tiers                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 10.3 Performance Targets

| Metric | Target | Measurement |
|---|---|---|
| API Response Time (p50) | < 200ms | CloudWatch Latency |
| API Response Time (p99) | < 2s | CloudWatch Latency |
| Repository Clone (50K LOC) | < 30s | Custom metric |
| Code Analysis (50K LOC) | < 120s | Step Functions duration |
| AI Assessment | < 90s | Bedrock invocation time |
| Terraform Generation | < 60s | Custom metric |
| Full Pipeline (end-to-end) | < 15 minutes | Step Functions total |
| Concurrent Assessments | 50+ simultaneous | Load testing |
| WebSocket Latency | < 100ms | Custom metric |
| Dashboard Load Time | < 1.5s | Lighthouse |

### 10.4 Caching Strategy

| Cache Layer | Technology | TTL | Use Case |
|---|---|---|---|
| **Browser** | Service Worker + IndexedDB | Session | UI assets, user preferences |
| **CDN** | CloudFront | 24h (static), 60s (API) | Static assets, public API responses |
| **API** | ElastiCache Redis | 5-60 min | Assessment results, project metadata |
| **Database** | Aurora query cache | Auto | Frequent read queries |
| **AI Prompts** | Redis | 24h | Compiled prompt templates |
| **AI Responses** | Redis (hash of input) | 1h | Identical analysis cache |

#### Cache Implementation

```java
@Service
public class AssessmentCacheService {

    private final RedisTemplate<String, AssessmentResult> redisTemplate;
    
    @Cacheable(value = "assessments", key = "#projectId + ':' + #commitHash",
               unless = "#result.status == 'IN_PROGRESS'")
    public AssessmentResult getAssessment(String projectId, String commitHash) {
        return assessmentRepository.findByProjectAndCommit(projectId, commitHash);
    }
    
    @CacheEvict(value = "assessments", key = "#projectId + ':*'")
    public void invalidateProject(String projectId) {
        // Triggered when new analysis is requested
    }
}
```

### 10.5 Rate Limiting & Throttling

| Resource | Free Tier | Standard | Enterprise |
|---|---|---|---|
| Assessments/day | 5 | 50 | Unlimited |
| Concurrent assessments | 1 | 5 | 20 |
| AI tokens/month | 100K | 1M | 10M |
| Deployments/day | 2 | 20 | Unlimited |
| API requests/minute | 60 | 600 | 6000 |
| Storage (repos) | 1 GB | 50 GB | 500 GB |

#### Rate Limiter Implementation

```java
@Component
public class TenantRateLimiter {

    private final RedisTemplate<String, String> redis;

    public boolean isAllowed(String tenantId, String resource, int limit, Duration window) {
        String key = String.format("rate:%s:%s:%d", tenantId, resource, 
                                    Instant.now().getEpochSecond() / window.getSeconds());
        Long count = redis.opsForValue().increment(key);
        if (count == 1) {
            redis.expire(key, window);
        }
        return count <= limit;
    }
}
```

### 10.6 Database Scaling Strategy

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                      Database Architecture                                     │
│                                                                               │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │                    Aurora PostgreSQL Cluster                              ││
│  │                                                                          ││
│  │  ┌────────────────┐    ┌────────────────┐    ┌────────────────┐        ││
│  │  │    Writer       │    │  Reader (AZ-b) │    │  Reader (AZ-c) │        ││
│  │  │    (AZ-a)       │    │                 │    │                 │        ││
│  │  │  • Writes       │    │  • Reads        │    │  • Reads        │        ││
│  │  │  • Transactions │    │  • Reporting    │    │  • Analytics    │        ││
│  │  └────────────────┘    └────────────────┘    └────────────────┘        ││
│  │                                                                          ││
│  │  Auto-scaling: Readers scale 1→5 based on CPU > 60%                     ││
│  │  Instance type: r6g.large (can scale to r6g.2xlarge)                    ││
│  │  Storage: Auto-scaling up to 128 TiB                                     ││
│  └─────────────────────────────────────────────────────────────────────────┘│
│                                                                               │
│  ┌─────────────────────────────────────────────────────────────────────────┐│
│  │                    DynamoDB (On-Demand)                                   ││
│  │                                                                          ││
│  │  Tables:                                                                  ││
│  │  • modernize-jobs (PK: jobId, GSI: tenantId-status)                     ││
│  │  • modernize-sessions (PK: sessionId, TTL: 24h)                         ││
│  │  • modernize-tf-locks (PK: LockID)                                      ││
│  │  • modernize-events (PK: tenantId, SK: timestamp)                       ││
│  │                                                                          ││
│  │  Capacity: On-demand (auto-scales to any traffic level)                  ││
│  └─────────────────────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## Appendices

### Appendix A: Glossary

| Term | Definition |
|---|---|
| **6R Strategies** | Rehost, Replatform, Refactor, Repurchase, Retire, Retain |
| **Landing Zone** | Pre-configured, secure, multi-account AWS environment |
| **Strangler Fig** | Pattern for incremental migration from monolith to microservices |
| **IaC** | Infrastructure as Code |
| **ADR** | Architecture Decision Record |
| **CMK** | Customer Master Key (KMS) |
| **SCP** | Service Control Policy |
| **CfCT** | Customizations for Control Tower |

### Appendix B: Related Documents

| Document | Description |
|---|---|
| `02-api-specification.md` | Complete OpenAPI 3.1 specification |
| `03-data-model.md` | Database schema and entity relationships |
| `04-ai-prompt-catalog.md` | All prompt templates and versioning strategy |
| `05-terraform-modules.md` | Generated Terraform module specifications |
| `06-security-controls.md` | Detailed security control matrix |
| `07-operations-runbook.md` | Operational procedures and incident response |
| `08-testing-strategy.md` | Test pyramid and quality gates |
| `09-deployment-guide.md` | Platform deployment procedures |
| `10-cost-model.md` | Pricing tiers and cost projections |

### Appendix C: Architecture Decision Records (ADR Summary)

| ADR # | Decision | Status | Date |
|---|---|---|---|
| ADR-001 | Use ECS Fargate over EKS for platform hosting | Accepted | 2026-01-15 |
| ADR-002 | Use Aurora PostgreSQL over DynamoDB as primary store | Accepted | 2026-01-20 |
| ADR-003 | Use Step Functions over custom orchestration | Accepted | 2026-02-01 |
| ADR-004 | Use Amazon Bedrock over self-hosted models | Accepted | 2026-02-10 |
| ADR-005 | Multi-tenant shared compute with isolated data | Accepted | 2026-02-15 |
| ADR-006 | Generate Terraform (not CDK/CloudFormation) | Accepted | 2026-03-01 |
| ADR-007 | Use Cognito with federation over custom auth | Accepted | 2026-03-05 |
| ADR-008 | Event-driven architecture with EventBridge | Accepted | 2026-03-10 |
| ADR-009 | Java 21 with virtual threads for backend | Accepted | 2026-03-15 |
| ADR-010 | Support multiple Git providers from day one | Accepted | 2026-03-20 |

### Appendix D: Non-Functional Requirements

| Category | Requirement | Target |
|---|---|---|
| **Availability** | Platform uptime | 99.9% (8.76h downtime/year) |
| **Recovery** | RTO / RPO | 1 hour / 15 minutes |
| **Compliance** | Data residency | Regional (configurable) |
| **Compliance** | Audit trail | 7 years retention |
| **Performance** | Max concurrent users | 500 |
| **Performance** | Max concurrent assessments | 100 |
| **Security** | Penetration testing | Quarterly |
| **Security** | Vulnerability patching | Critical: 24h, High: 7d |
| **Data** | Backup frequency | Continuous (Aurora) + Daily (S3) |
| **Data** | Retention (customer code) | 90 days post-project |

---

*End of Document*
