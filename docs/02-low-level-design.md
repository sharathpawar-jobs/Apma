# Low-Level Design (LLD) — AI-Powered Application Modernization Platform

**Version:** 1.0  
**Date:** 2026-07-23  
**Status:** Draft  

---

## Table of Contents

1. [Project Folder Structure](#1-project-folder-structure)
2. [Database Schema](#2-database-schema)
3. [REST API Specification](#3-rest-api-specification)
4. [Class Diagrams](#4-class-diagrams)
5. [Sequence Diagrams](#5-sequence-diagrams)
6. [State Machine](#6-state-machine)
7. [Error Handling Strategy](#7-error-handling-strategy)
8. [Event-Driven Design](#8-event-driven-design)
9. [Configuration Management](#9-configuration-management)

---

## 1. Project Folder Structure

```
modernization-platform/
│
├── frontend/                                    # React 18 + TypeScript SPA (Vite)
│   ├── public/
│   │   ├── favicon.ico
│   │   ├── index.html
│   │   └── assets/                             # Static assets (logos, fonts)
│   ├── src/
│   │   ├── components/                         # Reusable UI components
│   │   │   ├── common/
│   │   │   │   ├── Button/
│   │   │   │   │   ├── Button.tsx
│   │   │   │   │   ├── Button.test.tsx
│   │   │   │   │   └── Button.module.css
│   │   │   │   ├── Modal/
│   │   │   │   ├── Table/
│   │   │   │   ├── Card/
│   │   │   │   ├── Loader/
│   │   │   │   ├── Badge/
│   │   │   │   ├── Tabs/
│   │   │   │   ├── Stepper/
│   │   │   │   ├── Toast/
│   │   │   │   └── ProgressBar/
│   │   │   ├── layout/
│   │   │   │   ├── Sidebar/
│   │   │   │   │   ├── Sidebar.tsx
│   │   │   │   │   └── SidebarNav.tsx
│   │   │   │   ├── Header/
│   │   │   │   │   ├── Header.tsx
│   │   │   │   │   └── UserMenu.tsx
│   │   │   │   ├── Footer/
│   │   │   │   └── MainLayout.tsx
│   │   │   ├── charts/
│   │   │   │   ├── DependencyGraph.tsx         # D3.js dependency visualization
│   │   │   │   ├── ArchitectureDiagram.tsx     # Architecture topology
│   │   │   │   ├── CostBreakdownChart.tsx      # Cost pie/bar charts
│   │   │   │   ├── TimelineChart.tsx           # Project timeline Gantt
│   │   │   │   └── MetricsChart.tsx            # Code metrics visualization
│   │   │   ├── forms/
│   │   │   │   ├── RepoConnectionForm.tsx
│   │   │   │   ├── AWSCredentialsForm.tsx
│   │   │   │   ├── ProjectConfigForm.tsx
│   │   │   │   └── DeploymentOptionsForm.tsx
│   │   │   └── wizards/
│   │   │       ├── ModernizationWizard.tsx
│   │   │       └── WizardStep.tsx
│   │   │
│   │   ├── pages/                              # Route-level page components
│   │   │   ├── Login/
│   │   │   │   ├── LoginPage.tsx               # OAuth2/Cognito login
│   │   │   │   └── LoginPage.module.css
│   │   │   ├── Home/
│   │   │   │   ├── HomePage.tsx                # Dashboard overview with project list
│   │   │   │   ├── ProjectCard.tsx
│   │   │   │   └── QuickActions.tsx
│   │   │   ├── NewProject/
│   │   │   │   ├── NewProjectPage.tsx          # Create/configure new project
│   │   │   │   ├── SourceTypeSelector.tsx
│   │   │   │   └── TechnologyStackSelector.tsx
│   │   │   ├── RepoAnalyzer/
│   │   │   │   ├── RepoAnalyzerPage.tsx        # Repository connection & scanning
│   │   │   │   ├── RepoConnectPanel.tsx
│   │   │   │   ├── ScanProgressPanel.tsx
│   │   │   │   └── RepoStructureTree.tsx
│   │   │   ├── CodeAssessment/
│   │   │   │   ├── CodeAssessmentPage.tsx      # AI-driven code quality assessment
│   │   │   │   ├── ComplexityPanel.tsx
│   │   │   │   ├── DependencyPanel.tsx
│   │   │   │   ├── SecurityPanel.tsx
│   │   │   │   └── TechDebtPanel.tsx
│   │   │   ├── ArchitectureRecommendation/
│   │   │   │   ├── ArchRecommendationPage.tsx  # AI architecture suggestions
│   │   │   │   ├── CurrentArchView.tsx
│   │   │   │   ├── TargetArchView.tsx
│   │   │   │   └── MigrationPathPanel.tsx
│   │   │   ├── AWSCredentials/
│   │   │   │   ├── AWSCredentialsPage.tsx      # AWS account configuration
│   │   │   │   ├── AccountConnectionForm.tsx
│   │   │   │   └── PermissionValidation.tsx
│   │   │   ├── LandingZone/
│   │   │   │   ├── LandingZonePage.tsx         # AWS Landing Zone setup
│   │   │   │   ├── AccountStructure.tsx
│   │   │   │   ├── NetworkingConfig.tsx
│   │   │   │   └── SecurityGuardrails.tsx
│   │   │   ├── Infrastructure/
│   │   │   │   ├── InfrastructurePage.tsx      # IaC review and customization
│   │   │   │   ├── TerraformPreview.tsx
│   │   │   │   ├── ResourceTopology.tsx
│   │   │   │   └── CostEstimatePanel.tsx
│   │   │   ├── Containerization/
│   │   │   │   ├── ContainerizationPage.tsx    # Dockerfile & container config
│   │   │   │   ├── DockerfilePreview.tsx
│   │   │   │   ├── ServiceDecomposition.tsx
│   │   │   │   └── ContainerRegistry.tsx
│   │   │   ├── ECSDeployment/
│   │   │   │   ├── ECSDeploymentPage.tsx       # ECS/Fargate deployment config
│   │   │   │   ├── ClusterConfig.tsx
│   │   │   │   ├── TaskDefinitionPanel.tsx
│   │   │   │   └── ServiceScalingPanel.tsx
│   │   │   ├── CICD/
│   │   │   │   ├── CICDPage.tsx                # CI/CD pipeline configuration
│   │   │   │   ├── PipelineVisualizer.tsx
│   │   │   │   ├── StageEditor.tsx
│   │   │   │   └── EnvironmentConfig.tsx
│   │   │   ├── Status/
│   │   │   │   ├── StatusPage.tsx              # Real-time deployment status
│   │   │   │   ├── DeploymentTimeline.tsx
│   │   │   │   └── HealthChecks.tsx
│   │   │   ├── Logs/
│   │   │   │   ├── LogsPage.tsx                # Centralized log viewer
│   │   │   │   ├── LogStream.tsx
│   │   │   │   └── LogFilter.tsx
│   │   │   ├── Reports/
│   │   │   │   ├── ReportsPage.tsx             # Assessment & modernization reports
│   │   │   │   ├── ReportViewer.tsx
│   │   │   │   └── ReportCompare.tsx
│   │   │   ├── CostEstimation/
│   │   │   │   ├── CostEstimationPage.tsx      # AWS cost projections
│   │   │   │   ├── MonthlyBreakdown.tsx
│   │   │   │   ├── ServiceCostTable.tsx
│   │   │   │   └── SavingsComparison.tsx
│   │   │   └── Downloads/
│   │   │       ├── DownloadsPage.tsx           # Generated artifacts download center
│   │   │       ├── ArtifactList.tsx
│   │   │       └── DownloadCard.tsx
│   │   │
│   │   ├── services/                           # API client layer
│   │   │   ├── api.ts                          # Axios instance with interceptors
│   │   │   ├── authService.ts                  # Authentication API calls
│   │   │   ├── projectService.ts               # Project CRUD operations
│   │   │   ├── analysisService.ts              # Code analysis API calls
│   │   │   ├── assessmentService.ts            # AI assessment API calls
│   │   │   ├── infrastructureService.ts        # Infrastructure API calls
│   │   │   ├── deploymentService.ts            # Deployment API calls
│   │   │   ├── reportService.ts                # Report generation API calls
│   │   │   ├── costService.ts                  # Cost estimation API calls
│   │   │   ├── logsService.ts                  # Log streaming API calls
│   │   │   └── websocketService.ts             # WebSocket connection management
│   │   │
│   │   ├── store/                              # Redux Toolkit state management
│   │   │   ├── index.ts                        # Store configuration
│   │   │   ├── slices/
│   │   │   │   ├── authSlice.ts                # Authentication state
│   │   │   │   ├── projectSlice.ts             # Project data state
│   │   │   │   ├── analysisSlice.ts            # Analysis results state
│   │   │   │   ├── deploymentSlice.ts          # Deployment status state
│   │   │   │   ├── notificationSlice.ts        # Toast/notification state
│   │   │   │   └── uiSlice.ts                  # UI preferences state
│   │   │   └── middleware/
│   │   │       ├── websocketMiddleware.ts      # WebSocket event handling
│   │   │       └── errorMiddleware.ts          # Global error handling
│   │   │
│   │   ├── hooks/                              # Custom React hooks
│   │   │   ├── useAuth.ts                      # Authentication hook
│   │   │   ├── useProject.ts                   # Project operations hook
│   │   │   ├── useWebSocket.ts                 # WebSocket subscription hook
│   │   │   ├── usePolling.ts                   # Status polling hook
│   │   │   ├── useFileUpload.ts                # File upload with progress
│   │   │   └── useDeploymentStatus.ts          # Deployment tracking hook
│   │   │
│   │   ├── types/                              # TypeScript interfaces & types
│   │   │   ├── project.types.ts                # Project domain types
│   │   │   ├── analysis.types.ts               # Analysis result types
│   │   │   ├── assessment.types.ts             # Assessment types
│   │   │   ├── infrastructure.types.ts         # Infrastructure config types
│   │   │   ├── deployment.types.ts             # Deployment types
│   │   │   ├── report.types.ts                 # Report types
│   │   │   ├── api.types.ts                    # API request/response types
│   │   │   └── common.types.ts                 # Shared types (enums, generics)
│   │   │
│   │   ├── utils/                              # Utility functions
│   │   │   ├── formatters.ts                   # Date, number, size formatters
│   │   │   ├── validators.ts                   # Form validation rules
│   │   │   ├── constants.ts                    # App constants
│   │   │   ├── routeConfig.ts                  # Route definitions
│   │   │   └── errorHandler.ts                 # Error formatting utilities
│   │   │
│   │   ├── App.tsx
│   │   ├── main.tsx
│   │   └── vite-env.d.ts
│   │
│   ├── .env.example
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── tailwind.config.ts
│   ├── package.json
│   └── Dockerfile
│
├── backend/                                     # Spring Boot 3.x REST API (Java 21)
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/modernize/platform/
│   │   │   │   ├── ModernizationPlatformApplication.java
│   │   │   │   │
│   │   │   │   ├── controller/                 # REST API controllers
│   │   │   │   │   ├── AuthController.java             # /api/v1/auth/**
│   │   │   │   │   ├── ProjectController.java          # /api/v1/projects/**
│   │   │   │   │   ├── AnalysisController.java         # /api/v1/analysis/**
│   │   │   │   │   ├── AssessmentController.java       # /api/v1/assessments/**
│   │   │   │   │   ├── ArchitectureController.java     # /api/v1/architecture/**
│   │   │   │   │   ├── InfrastructureController.java   # /api/v1/infrastructure/**
│   │   │   │   │   ├── DeploymentController.java       # /api/v1/deployments/**
│   │   │   │   │   ├── ContainerizationController.java # /api/v1/containerization/**
│   │   │   │   │   ├── CICDController.java             # /api/v1/cicd/**
│   │   │   │   │   ├── LandingZoneController.java      # /api/v1/landing-zone/**
│   │   │   │   │   ├── ReportController.java           # /api/v1/reports/**
│   │   │   │   │   ├── CostController.java             # /api/v1/cost/**
│   │   │   │   │   ├── LogController.java              # /api/v1/logs/**
│   │   │   │   │   ├── DownloadController.java         # /api/v1/downloads/**
│   │   │   │   │   ├── AWSCredentialController.java    # /api/v1/aws-credentials/**
│   │   │   │   │   └── WebSocketController.java        # /ws/** endpoints
│   │   │   │   │
│   │   │   │   ├── service/                    # Business logic layer
│   │   │   │   │   ├── AuthService.java
│   │   │   │   │   ├── ProjectService.java
│   │   │   │   │   ├── RepositoryAnalysisService.java
│   │   │   │   │   ├── CodeAssessmentService.java
│   │   │   │   │   ├── ArchitectureService.java
│   │   │   │   │   ├── InfrastructureService.java
│   │   │   │   │   ├── DeploymentOrchestrationService.java
│   │   │   │   │   ├── ContainerizationService.java
│   │   │   │   │   ├── CICDService.java
│   │   │   │   │   ├── LandingZoneService.java
│   │   │   │   │   ├── ReportGenerationService.java
│   │   │   │   │   ├── CostEstimationService.java
│   │   │   │   │   ├── ArtifactStorageService.java
│   │   │   │   │   ├── NotificationService.java
│   │   │   │   │   ├── AWSCredentialService.java
│   │   │   │   │   ├── EventPublisherService.java
│   │   │   │   │   └── impl/                  # Service implementations
│   │   │   │   │       ├── ProjectServiceImpl.java
│   │   │   │   │       ├── RepositoryAnalysisServiceImpl.java
│   │   │   │   │       └── ...
│   │   │   │   │
│   │   │   │   ├── repository/                 # Spring Data JPA repositories
│   │   │   │   │   ├── ProjectRepository.java
│   │   │   │   │   ├── AnalysisResultRepository.java
│   │   │   │   │   ├── AssessmentRepository.java
│   │   │   │   │   ├── DeploymentRepository.java
│   │   │   │   │   ├── InfrastructureConfigRepository.java
│   │   │   │   │   ├── ArtifactRepository.java
│   │   │   │   │   ├── AuditLogRepository.java
│   │   │   │   │   ├── UserRepository.java
│   │   │   │   │   └── CostEstimateRepository.java
│   │   │   │   │
│   │   │   │   ├── model/                      # JPA entity classes
│   │   │   │   │   ├── Project.java
│   │   │   │   │   ├── User.java
│   │   │   │   │   ├── AnalysisResult.java
│   │   │   │   │   ├── Assessment.java
│   │   │   │   │   ├── ArchitectureRecommendation.java
│   │   │   │   │   ├── InfrastructureConfig.java
│   │   │   │   │   ├── Deployment.java
│   │   │   │   │   ├── DeploymentStep.java
│   │   │   │   │   ├── Artifact.java
│   │   │   │   │   ├── CostEstimate.java
│   │   │   │   │   ├── AWSCredential.java
│   │   │   │   │   ├── LandingZoneConfig.java
│   │   │   │   │   ├── CICDPipeline.java
│   │   │   │   │   ├── ContainerConfig.java
│   │   │   │   │   ├── AuditLog.java
│   │   │   │   │   ├── ProjectEvent.java
│   │   │   │   │   └── enums/
│   │   │   │   │       ├── ProjectStatus.java
│   │   │   │   │       ├── DeploymentStatus.java
│   │   │   │   │       ├── AnalysisType.java
│   │   │   │   │       ├── ArtifactType.java
│   │   │   │   │       └── TechnologyStack.java
│   │   │   │   │
│   │   │   │   ├── dto/                        # Data Transfer Objects
│   │   │   │   │   ├── request/
│   │   │   │   │   │   ├── CreateProjectRequest.java
│   │   │   │   │   │   ├── StartAnalysisRequest.java
│   │   │   │   │   │   ├── AWSCredentialRequest.java
│   │   │   │   │   │   ├── DeploymentRequest.java
│   │   │   │   │   │   ├── InfrastructureRequest.java
│   │   │   │   │   │   ├── ContainerizationRequest.java
│   │   │   │   │   │   ├── CICDRequest.java
│   │   │   │   │   │   └── LandingZoneRequest.java
│   │   │   │   │   ├── response/
│   │   │   │   │   │   ├── ProjectResponse.java
│   │   │   │   │   │   ├── AnalysisResponse.java
│   │   │   │   │   │   ├── AssessmentResponse.java
│   │   │   │   │   │   ├── ArchitectureResponse.java
│   │   │   │   │   │   ├── DeploymentStatusResponse.java
│   │   │   │   │   │   ├── CostEstimateResponse.java
│   │   │   │   │   │   ├── ReportResponse.java
│   │   │   │   │   │   ├── ArtifactResponse.java
│   │   │   │   │   │   └── ErrorResponse.java
│   │   │   │   │   └── event/
│   │   │   │   │       ├── ProjectEventDTO.java
│   │   │   │   │       ├── DeploymentEventDTO.java
│   │   │   │   │       └── AnalysisEventDTO.java
│   │   │   │   │
│   │   │   │   ├── config/                     # Spring configuration
│   │   │   │   │   ├── SecurityConfig.java             # Spring Security + OAuth2
│   │   │   │   │   ├── WebSocketConfig.java            # STOMP WebSocket config
│   │   │   │   │   ├── AsyncConfig.java                # Async thread pool config
│   │   │   │   │   ├── CorsConfig.java                 # CORS configuration
│   │   │   │   │   ├── SwaggerConfig.java              # OpenAPI/Swagger docs
│   │   │   │   │   ├── CacheConfig.java                # Redis cache config
│   │   │   │   │   ├── AWSConfig.java                  # AWS SDK configuration
│   │   │   │   │   ├── EventBusConfig.java             # Event bus/SQS config
│   │   │   │   │   └── DatabaseConfig.java             # DataSource + Flyway
│   │   │   │   │
│   │   │   │   ├── security/                   # Security components
│   │   │   │   │   ├── JwtTokenProvider.java
│   │   │   │   │   ├── JwtAuthenticationFilter.java
│   │   │   │   │   ├── OAuth2SuccessHandler.java
│   │   │   │   │   ├── UserDetailsServiceImpl.java
│   │   │   │   │   └── AWSCredentialEncryptor.java
│   │   │   │   │
│   │   │   │   ├── exception/                  # Exception handling
│   │   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   │   ├── AnalysisException.java
│   │   │   │   │   ├── DeploymentException.java
│   │   │   │   │   ├── AWSCredentialException.java
│   │   │   │   │   └── ValidationException.java
│   │   │   │   │
│   │   │   │   ├── event/                      # Domain events
│   │   │   │   │   ├── AnalysisCompletedEvent.java
│   │   │   │   │   ├── AssessmentCompletedEvent.java
│   │   │   │   │   ├── DeploymentStatusChangedEvent.java
│   │   │   │   │   ├── InfrastructureProvisionedEvent.java
│   │   │   │   │   └── ProjectStateChangedEvent.java
│   │   │   │   │
│   │   │   │   └── mapper/                     # MapStruct mappers
│   │   │   │       ├── ProjectMapper.java
│   │   │   │       ├── AnalysisMapper.java
│   │   │   │       └── DeploymentMapper.java
│   │   │   │
│   │   │   └── resources/
│   │   │       ├── application.yml
│   │   │       ├── application-dev.yml
│   │   │       ├── application-prod.yml
│   │   │       ├── db/migration/               # Flyway migrations
│   │   │       │   ├── V1__initial_schema.sql
│   │   │       │   ├── V2__add_analysis_tables.sql
│   │   │       │   ├── V3__add_deployment_tables.sql
│   │   │       │   └── V4__add_audit_tables.sql
│   │   │       └── prompts/                    # AI prompt templates
│   │   │           ├── code-assessment.txt
│   │   │           ├── architecture-recommendation.txt
│   │   │           ├── containerization-strategy.txt
│   │   │           └── cost-estimation.txt
│   │   │
│   │   └── test/
│   │       └── java/com/modernize/platform/
│   │           ├── controller/
│   │           ├── service/
│   │           └── integration/
│   │
│   ├── pom.xml
│   ├── Dockerfile
│   └── docker-compose.yml
│
├── ai-service/                                  # Python AI Orchestration Service (FastAPI)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI application entry
│   │   ├── api/
│   │   │   ├── __init__.py
│   │   │   ├── routes/
│   │   │   │   ├── assessment.py               # /ai/assess endpoint
│   │   │   │   ├── architecture.py             # /ai/recommend-architecture
│   │   │   │   ├── modernization.py            # /ai/modernize
│   │   │   │   ├── cost.py                     # /ai/estimate-cost
│   │   │   │   └── health.py                   # /ai/health
│   │   │   └── dependencies.py
│   │   ├── core/
│   │   │   ├── config.py                       # Pydantic settings
│   │   │   ├── bedrock_client.py               # AWS Bedrock SDK wrapper
│   │   │   ├── prompt_manager.py               # Prompt template engine
│   │   │   ├── response_parser.py              # LLM response parsing
│   │   │   └── token_manager.py                # Token usage tracking
│   │   ├── models/
│   │   │   ├── assessment.py                   # Pydantic models for assessment
│   │   │   ├── architecture.py                 # Architecture recommendation models
│   │   │   ├── modernization.py                # Modernization plan models
│   │   │   └── cost.py                         # Cost estimation models
│   │   ├── prompts/
│   │   │   ├── templates/
│   │   │   │   ├── code_assessment_system.jinja2
│   │   │   │   ├── code_assessment_user.jinja2
│   │   │   │   ├── architecture_recommendation.jinja2
│   │   │   │   ├── containerization_strategy.jinja2
│   │   │   │   ├── migration_plan.jinja2
│   │   │   │   └── cost_estimation.jinja2
│   │   │   └── few_shot_examples/
│   │   │       ├── java_to_microservices.json
│   │   │       ├── dotnet_to_containers.json
│   │   │       └── monolith_decomposition.json
│   │   ├── chains/
│   │   │   ├── assessment_chain.py             # Multi-step assessment chain
│   │   │   ├── architecture_chain.py           # Architecture reasoning chain
│   │   │   ├── modernization_chain.py          # Code transformation chain
│   │   │   └── validation_chain.py             # Output validation chain
│   │   └── services/
│   │       ├── code_comprehension.py           # Code understanding service
│   │       ├── pattern_detection.py            # Design pattern detection
│   │       ├── dependency_analysis.py          # Dependency graph AI analysis
│   │       └── risk_assessment.py              # Migration risk scoring
│   ├── tests/
│   │   ├── test_assessment.py
│   │   ├── test_architecture.py
│   │   └── conftest.py
│   ├── requirements.txt
│   ├── Dockerfile
│   └── pyproject.toml
│
├── analyzers/                                   # Language-specific static analyzers
│   ├── common/                                  # Shared analyzer framework
│   │   ├── src/
│   │   │   ├── base_analyzer.py                # Abstract analyzer interface
│   │   │   ├── models.py                       # Shared analysis models
│   │   │   ├── metrics.py                      # Code metrics calculators
│   │   │   ├── dependency_resolver.py          # Dependency graph builder
│   │   │   └── output_formatter.py             # Standardized output format
│   │   └── proto/
│   │       └── analyzer.proto                  # gRPC service definition
│   │
│   ├── java-analyzer/                           # Java/Spring analyzer (Java)
│   │   ├── src/main/java/com/modernize/analyzer/java/
│   │   │   ├── JavaAnalyzerService.java        # Main analyzer service
│   │   │   ├── ASTParser.java                  # Java AST analysis (JavaParser)
│   │   │   ├── SpringAnnotationScanner.java    # Spring-specific scanning
│   │   │   ├── MavenDependencyResolver.java    # Maven dependency tree
│   │   │   ├── GradleDependencyResolver.java   # Gradle dependency tree
│   │   │   ├── J2EEPatternDetector.java        # Legacy J2EE pattern detection
│   │   │   ├── EndpointExtractor.java          # REST/SOAP endpoint discovery
│   │   │   ├── DatabaseAccessDetector.java     # JDBC/JPA/Hibernate patterns
│   │   │   └── ComplexityCalculator.java       # Cyclomatic complexity
│   │   ├── pom.xml
│   │   └── Dockerfile
│   │
│   ├── dotnet-analyzer/                         # .NET analyzer (C#)
│   │   ├── src/
│   │   │   ├── DotNetAnalyzerService.cs        # Main analyzer service
│   │   │   ├── RoslynAnalyzer.cs               # Roslyn-based code analysis
│   │   │   ├── NuGetDependencyResolver.cs      # NuGet package analysis
│   │   │   ├── AspNetPatternDetector.cs        # ASP.NET pattern detection
│   │   │   ├── EntityFrameworkDetector.cs      # EF/EF Core detection
│   │   │   ├── WCFServiceDetector.cs           # WCF service detection
│   │   │   └── WindowsServiceDetector.cs       # Windows service detection
│   │   ├── DotNetAnalyzer.csproj
│   │   └── Dockerfile
│   │
│   └── nodejs-analyzer/                         # Node.js analyzer (TypeScript)
│       ├── src/
│       │   ├── NodeAnalyzerService.ts          # Main analyzer service
│       │   ├── TypeScriptParser.ts             # TS/JS AST analysis
│       │   ├── NPMDependencyResolver.ts        # npm/yarn dependency tree
│       │   ├── ExpressPatternDetector.ts       # Express.js patterns
│       │   ├── FrameworkDetector.ts            # Framework detection (React, Angular, etc.)
│       │   ├── APIRouteExtractor.ts            # Route/endpoint extraction
│       │   └── DatabasePatternDetector.ts      # Sequelize/Mongoose/Prisma detection
│       ├── package.json
│       ├── tsconfig.json
│       └── Dockerfile
│
├── modernization-engine/                        # Code transformation engine (Python)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI service entry
│   │   ├── transformers/
│   │   │   ├── base_transformer.py             # Abstract transformer
│   │   │   ├── java_transformer.py             # Java code modernization
│   │   │   ├── dotnet_transformer.py           # .NET code modernization
│   │   │   ├── nodejs_transformer.py           # Node.js modernization
│   │   │   ├── monolith_decomposer.py          # Monolith → microservices
│   │   │   ├── api_modernizer.py               # SOAP → REST conversion
│   │   │   ├── database_migrator.py            # DB access modernization
│   │   │   └── config_externalizer.py          # Config externalization
│   │   ├── strategies/
│   │   │   ├── rehost.py                       # Lift-and-shift strategy
│   │   │   ├── replatform.py                   # Replatform strategy
│   │   │   ├── refactor.py                     # Refactor/re-architect strategy
│   │   │   └── strategy_selector.py            # Strategy recommendation engine
│   │   ├── templates/
│   │   │   ├── microservice_template/          # Microservice boilerplate
│   │   │   ├── spring_boot_template/           # Spring Boot template
│   │   │   ├── dotnet_core_template/           # .NET Core template
│   │   │   └── nodejs_template/                # Node.js template
│   │   └── validators/
│   │       ├── syntax_validator.py             # Generated code validation
│   │       ├── dependency_validator.py         # Dependency compatibility check
│   │       └── test_generator.py               # Unit test generation
│   ├── tests/
│   ├── requirements.txt
│   └── Dockerfile
│
├── terraform-generator/                         # IaC generation service (Python)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI service entry
│   │   ├── generators/
│   │   │   ├── base_generator.py               # Abstract TF generator
│   │   │   ├── vpc_generator.py                # VPC/networking module
│   │   │   ├── ecs_generator.py                # ECS/Fargate module
│   │   │   ├── rds_generator.py                # RDS/Aurora module
│   │   │   ├── elasticache_generator.py        # ElastiCache module
│   │   │   ├── alb_generator.py                # ALB/NLB module
│   │   │   ├── s3_generator.py                 # S3 module
│   │   │   ├── cloudfront_generator.py         # CloudFront module
│   │   │   ├── iam_generator.py                # IAM roles/policies module
│   │   │   ├── secrets_generator.py            # Secrets Manager module
│   │   │   ├── monitoring_generator.py         # CloudWatch/X-Ray module
│   │   │   └── waf_generator.py                # WAF module
│   │   ├── templates/                          # Jinja2 Terraform templates
│   │   │   ├── modules/
│   │   │   │   ├── vpc/
│   │   │   │   ├── ecs-cluster/
│   │   │   │   ├── ecs-service/
│   │   │   │   ├── rds/
│   │   │   │   ├── alb/
│   │   │   │   └── monitoring/
│   │   │   └── environments/
│   │   │       ├── dev.tfvars.j2
│   │   │       ├── staging.tfvars.j2
│   │   │       └── prod.tfvars.j2
│   │   ├── validators/
│   │   │   ├── terraform_validator.py          # HCL syntax validation
│   │   │   ├── security_validator.py           # Security best practices
│   │   │   └── cost_validator.py               # Cost guardrails
│   │   └── estimator/
│   │       ├── cost_calculator.py              # AWS pricing estimation
│   │       └── pricing_data.json               # Cached pricing data
│   ├── tests/
│   ├── requirements.txt
│   └── Dockerfile
│
├── landing-zone/                                # AWS Landing Zone templates
│   ├── templates/
│   │   ├── organization/
│   │   │   ├── main.tf                         # AWS Organizations setup
│   │   │   ├── accounts.tf                     # Account vending
│   │   │   └── scp.tf                          # Service Control Policies
│   │   ├── networking/
│   │   │   ├── transit-gateway/
│   │   │   ├── vpc-peering/
│   │   │   └── dns/
│   │   ├── security/
│   │   │   ├── guardduty.tf
│   │   │   ├── security-hub.tf
│   │   │   ├── config-rules.tf
│   │   │   └── cloudtrail.tf
│   │   ├── logging/
│   │   │   ├── central-logging.tf
│   │   │   └── log-archive.tf
│   │   └── baseline/
│   │       ├── iam-baseline.tf
│   │       ├── vpc-baseline.tf
│   │       └── monitoring-baseline.tf
│   ├── customizations/
│   │   ├── industry/
│   │   │   ├── healthcare.tf                   # HIPAA-compliant defaults
│   │   │   ├── financial.tf                    # PCI-DSS defaults
│   │   │   └── general.tf                      # Standard defaults
│   │   └── size/
│   │       ├── startup.tf                      # Minimal setup
│   │       ├── mid-market.tf                   # Multi-account
│   │       └── enterprise.tf                   # Full OU structure
│   ├── validators/
│   │   └── landing_zone_validator.py
│   └── README.md
│
├── cicd-generator/                              # CI/CD pipeline generation (Python)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI service entry
│   │   ├── generators/
│   │   │   ├── base_pipeline.py                # Abstract pipeline generator
│   │   │   ├── codepipeline_generator.py       # AWS CodePipeline
│   │   │   ├── github_actions_generator.py     # GitHub Actions
│   │   │   ├── gitlab_ci_generator.py          # GitLab CI/CD
│   │   │   └── jenkins_generator.py            # Jenkinsfile
│   │   ├── templates/
│   │   │   ├── codepipeline/
│   │   │   │   ├── pipeline.yaml.j2
│   │   │   │   ├── buildspec.yml.j2
│   │   │   │   └── appspec.yml.j2
│   │   │   ├── github-actions/
│   │   │   │   ├── build.yml.j2
│   │   │   │   ├── deploy.yml.j2
│   │   │   │   └── test.yml.j2
│   │   │   └── stages/
│   │   │       ├── build_stage.j2
│   │   │       ├── test_stage.j2
│   │   │       ├── security_scan_stage.j2
│   │   │       ├── deploy_stage.j2
│   │   │       └── approval_stage.j2
│   │   └── validators/
│   │       └── pipeline_validator.py           # Pipeline YAML validation
│   ├── tests/
│   ├── requirements.txt
│   └── Dockerfile
│
├── report-generator/                            # Report generation service (Python)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI service entry
│   │   ├── generators/
│   │   │   ├── pdf_generator.py                # PDF report (WeasyPrint)
│   │   │   ├── html_generator.py               # HTML report
│   │   │   ├── executive_summary.py            # Executive summary generator
│   │   │   └── technical_report.py             # Detailed technical report
│   │   ├── templates/
│   │   │   ├── base.html                       # Base HTML template
│   │   │   ├── assessment_report.html          # Code assessment report
│   │   │   ├── architecture_report.html        # Architecture recommendation
│   │   │   ├── migration_plan.html             # Migration plan document
│   │   │   ├── cost_report.html                # Cost estimation report
│   │   │   └── deployment_report.html          # Post-deployment report
│   │   ├── charts/
│   │   │   ├── complexity_chart.py             # Code complexity charts
│   │   │   ├── dependency_chart.py             # Dependency visualization
│   │   │   ├── cost_chart.py                   # Cost breakdown charts
│   │   │   └── timeline_chart.py               # Project timeline
│   │   └── assets/
│   │       ├── css/
│   │       ├── fonts/
│   │       └── images/
│   ├── tests/
│   ├── requirements.txt
│   └── Dockerfile
│
├── deployment-engine/                           # AWS deployment orchestration (Python)
│   ├── app/
│   │   ├── __init__.py
│   │   ├── main.py                             # FastAPI service entry
│   │   ├── orchestrator/
│   │   │   ├── deployment_orchestrator.py      # Main orchestration logic
│   │   │   ├── step_executor.py                # Individual step execution
│   │   │   ├── rollback_manager.py             # Rollback coordination
│   │   │   └── health_checker.py               # Post-deployment health checks
│   │   ├── providers/
│   │   │   ├── terraform_runner.py             # Terraform plan/apply wrapper
│   │   │   ├── docker_builder.py               # Docker image build/push
│   │   │   ├── ecs_deployer.py                 # ECS service deployment
│   │   │   ├── ecr_manager.py                  # ECR repository management
│   │   │   ├── route53_manager.py              # DNS management
│   │   │   └── cloudformation_runner.py        # CFN stack operations
│   │   ├── strategies/
│   │   │   ├── blue_green.py                   # Blue/green deployment
│   │   │   ├── rolling.py                      # Rolling deployment
│   │   │   └── canary.py                       # Canary deployment
│   │   └── notifications/
│   │       ├── webhook_notifier.py             # Webhook notifications
│   │       ├── sns_notifier.py                 # SNS notifications
│   │       └── websocket_notifier.py           # Real-time UI updates
│   ├── tests/
│   ├── requirements.txt
│   └── Dockerfile
│
├── infrastructure/                              # Platform's own infrastructure
│   ├── terraform/
│   │   ├── environments/
│   │   │   ├── dev/
│   │   │   │   ├── main.tf
│   │   │   │   ├── variables.tf
│   │   │   │   └── terraform.tfvars
│   │   │   ├── staging/
│   │   │   └── prod/
│   │   ├── modules/
│   │   │   ├── vpc/                            # Platform VPC
│   │   │   ├── ecs/                            # Platform ECS cluster
│   │   │   ├── rds/                            # PostgreSQL RDS
│   │   │   ├── elasticache/                    # Redis cluster
│   │   │   ├── s3/                             # Artifact storage
│   │   │   ├── cognito/                        # User authentication
│   │   │   ├── alb/                            # Load balancer
│   │   │   ├── ecr/                            # Container registry
│   │   │   ├── sqs/                            # Message queues
│   │   │   ├── cloudwatch/                     # Monitoring & alerting
│   │   │   └── secrets-manager/                # Secrets
│   │   └── backend.tf                          # Remote state config
│   ├── helm/
│   │   └── modernization-platform/
│   │       ├── Chart.yaml
│   │       ├── values.yaml
│   │       └── templates/
│   └── scripts/
│       ├── bootstrap.sh                        # Initial setup script
│       ├── deploy.sh                           # Deployment script
│       └── teardown.sh                         # Cleanup script
│
├── docs/                                        # Documentation
│   ├── architecture/
│   │   ├── 01-high-level-design.md
│   │   ├── 02-low-level-design.md              # This document
│   │   ├── 03-deployment-architecture.md
│   │   └── diagrams/
│   │       ├── system-context.puml
│   │       ├── container-diagram.puml
│   │       └── sequence-diagrams/
│   ├── api/
│   │   ├── openapi.yaml                        # OpenAPI 3.0 specification
│   │   └── postman-collection.json
│   ├── runbooks/
│   │   ├── deployment-runbook.md
│   │   ├── incident-response.md
│   │   └── troubleshooting.md
│   ├── adr/                                    # Architecture Decision Records
│   │   ├── 001-use-event-driven-architecture.md
│   │   ├── 002-choose-bedrock-for-ai.md
│   │   └── 003-multi-language-analyzers.md
│   └── user-guide/
│       ├── getting-started.md
│       ├── project-workflow.md
│       └── faq.md
│
├── .github/
│   ├── workflows/
│   │   ├── ci.yml                              # CI pipeline
│   │   ├── cd-dev.yml                          # Deploy to dev
│   │   ├── cd-prod.yml                         # Deploy to prod
│   │   └── security-scan.yml                   # SAST/DAST
│   └── CODEOWNERS
│
├── docker-compose.yml                           # Local development stack
├── docker-compose.override.yml                  # Local overrides
├── Makefile                                     # Common operations
├── README.md                                    # Project overview
└── .gitignore
```

---

## 2. Database Schema

### 2.1 Entity Relationship Diagram (Textual)

```
┌──────────────┐     1:N     ┌──────────────────┐     1:N     ┌─────────────────┐
│    users     │────────────▶│    projects      │────────────▶│ analysis_results│
└──────────────┘             └──────────────────┘             └─────────────────┘
                                     │                                │
                                     │ 1:N                            │ 1:1
                                     ▼                                ▼
                             ┌──────────────────┐             ┌─────────────────┐
                             │   deployments    │             │   assessments   │
                             └──────────────────┘             └─────────────────┘
                                     │
                                     │ 1:N
                                     ▼
                             ┌──────────────────┐
                             │ deployment_steps │
                             └──────────────────┘
```

### 2.2 Table Definitions

#### `users`
```sql
CREATE TABLE users (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email               VARCHAR(255) NOT NULL UNIQUE,
    full_name           VARCHAR(255) NOT NULL,
    password_hash       VARCHAR(255),                    -- NULL for OAuth users
    avatar_url          VARCHAR(512),
    oauth_provider      VARCHAR(50),                     -- 'cognito', 'github', 'google'
    oauth_subject_id    VARCHAR(255),
    role                VARCHAR(50) NOT NULL DEFAULT 'USER',  -- USER, ADMIN, VIEWER
    organization_id     UUID REFERENCES organizations(id),
    is_active           BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at       TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_org ON users(organization_id);
```

#### `organizations`
```sql
CREATE TABLE organizations (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(255) NOT NULL,
    slug                VARCHAR(100) NOT NULL UNIQUE,
    plan_tier           VARCHAR(50) NOT NULL DEFAULT 'FREE', -- FREE, PRO, ENTERPRISE
    max_projects        INTEGER NOT NULL DEFAULT 3,
    settings            JSONB DEFAULT '{}',
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
```

#### `projects`
```sql
CREATE TABLE projects (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(255) NOT NULL,
    description         TEXT,
    owner_id            UUID NOT NULL REFERENCES users(id),
    organization_id     UUID REFERENCES organizations(id),
    status              VARCHAR(50) NOT NULL DEFAULT 'CREATED',
    -- CREATED, ANALYZING, ASSESSED, PLANNING, PROVISIONING, DEPLOYING, 
    -- DEPLOYED, FAILED, ARCHIVED
    
    -- Source configuration
    source_type         VARCHAR(50) NOT NULL,            -- GITHUB, GITLAB, BITBUCKET, ZIP_UPLOAD
    repository_url      VARCHAR(512),
    branch              VARCHAR(255) DEFAULT 'main',
    access_token_ref    VARCHAR(255),                    -- Secrets Manager ARN
    
    -- Technology detection
    primary_language    VARCHAR(50),                     -- JAVA, DOTNET, NODEJS
    framework           VARCHAR(100),                    -- spring-boot, aspnet, express
    detected_stack      JSONB DEFAULT '{}',              -- Full tech stack JSON
    
    -- Modernization config
    target_architecture VARCHAR(100),                    -- MICROSERVICES, CONTAINERIZED, SERVERLESS
    migration_strategy  VARCHAR(50),                     -- REHOST, REPLATFORM, REFACTOR
    target_aws_region   VARCHAR(20) DEFAULT 'us-east-1',
    
    -- Metadata
    metadata            JSONB DEFAULT '{}',
    tags                TEXT[] DEFAULT '{}',
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_projects_owner ON projects(owner_id);
CREATE INDEX idx_projects_org ON projects(organization_id);
CREATE INDEX idx_projects_status ON projects(status);
CREATE INDEX idx_projects_created ON projects(created_at DESC);
```

#### `analysis_results`
```sql
CREATE TABLE analysis_results (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    analysis_type       VARCHAR(50) NOT NULL,
    -- REPOSITORY_SCAN, DEPENDENCY_ANALYSIS, COMPLEXITY_ANALYSIS, 
    -- SECURITY_SCAN, API_DISCOVERY, DATABASE_DETECTION
    
    status              VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    -- PENDING, RUNNING, COMPLETED, FAILED
    
    -- Results
    summary             JSONB,                           -- High-level summary
    metrics             JSONB,                           -- Quantitative metrics
    findings            JSONB,                           -- Detailed findings array
    dependency_graph    JSONB,                           -- Dependency tree
    
    -- File inventory
    total_files         INTEGER,
    total_lines         INTEGER,
    language_breakdown  JSONB,                           -- {java: 45000, xml: 3000}
    
    -- Execution metadata
    started_at          TIMESTAMP WITH TIME ZONE,
    completed_at        TIMESTAMP WITH TIME ZONE,
    duration_ms         INTEGER,
    error_message       TEXT,
    
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_analysis_project ON analysis_results(project_id);
CREATE INDEX idx_analysis_type ON analysis_results(analysis_type);
CREATE INDEX idx_analysis_status ON analysis_results(status);
```

#### `assessments`
```sql
CREATE TABLE assessments (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    analysis_result_id      UUID REFERENCES analysis_results(id),
    
    -- AI Assessment Results
    overall_score           DECIMAL(3,1),               -- 0.0 - 10.0 modernization readiness
    complexity_score        DECIMAL(3,1),               -- Code complexity rating
    maintainability_score   DECIMAL(3,1),               -- Maintainability index
    security_score          DECIMAL(3,1),               -- Security posture rating
    cloud_readiness_score   DECIMAL(3,1),               -- Cloud-native readiness
    
    -- Detailed assessment
    strengths               JSONB,                      -- Array of strengths
    weaknesses              JSONB,                      -- Array of weaknesses
    risks                   JSONB,                      -- Risk items with severity
    recommendations         JSONB,                      -- Prioritized recommendations
    
    -- Modernization effort estimate
    estimated_effort_days   INTEGER,
    estimated_complexity    VARCHAR(20),                 -- LOW, MEDIUM, HIGH, CRITICAL
    
    -- AI metadata
    ai_model_used           VARCHAR(100),               -- claude-3-sonnet, etc.
    prompt_tokens_used      INTEGER,
    completion_tokens_used  INTEGER,
    confidence_score        DECIMAL(3,2),               -- 0.00 - 1.00
    
    status                  VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_assessments_project ON assessments(project_id);
```

#### `architecture_recommendations`
```sql
CREATE TABLE architecture_recommendations (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    assessment_id           UUID REFERENCES assessments(id),
    
    -- Current architecture
    current_architecture    JSONB NOT NULL,              -- Current arch description
    current_patterns        JSONB,                      -- Detected patterns
    
    -- Recommended architecture
    target_architecture     JSONB NOT NULL,              -- Target arch description
    service_decomposition   JSONB,                      -- Microservice boundaries
    data_strategy           JSONB,                      -- Database per service strategy
    communication_patterns  JSONB,                      -- Sync/async patterns
    
    -- Migration path
    migration_phases        JSONB,                      -- Phased migration plan
    breaking_changes        JSONB,                      -- Identified breaking changes
    
    -- AWS services mapping
    aws_services            JSONB,                      -- Recommended AWS services
    
    -- Comparison metrics
    estimated_improvement   JSONB,                      -- Before/after metrics
    
    status                  VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    approved_by             UUID REFERENCES users(id),
    approved_at             TIMESTAMP WITH TIME ZONE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_arch_rec_project ON architecture_recommendations(project_id);
```

#### `infrastructure_configs`
```sql
CREATE TABLE infrastructure_configs (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    -- Infrastructure definition
    config_type             VARCHAR(50) NOT NULL,        -- TERRAFORM, CLOUDFORMATION
    environment             VARCHAR(50) NOT NULL,        -- dev, staging, prod
    
    -- VPC/Networking
    vpc_config              JSONB,
    -- {cidr: "10.0.0.0/16", azs: 3, nat_gateways: 2, ...}
    
    -- Compute
    compute_config          JSONB,
    -- {type: "ECS_FARGATE", cpu: 512, memory: 1024, min_instances: 2, ...}
    
    -- Database
    database_config         JSONB,
    -- {engine: "aurora-postgresql", instance_class: "db.r6g.large", ...}
    
    -- Cache
    cache_config            JSONB,
    -- {engine: "redis", node_type: "cache.r6g.large", ...}
    
    -- Load Balancer
    lb_config               JSONB,
    
    -- Monitoring
    monitoring_config       JSONB,
    
    -- Generated Terraform
    terraform_code          TEXT,                        -- Generated .tf content
    terraform_plan_output   TEXT,                        -- terraform plan output
    
    -- State
    status                  VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    -- DRAFT, VALIDATED, APPROVED, PROVISIONING, PROVISIONED, FAILED
    
    estimated_monthly_cost  DECIMAL(10,2),
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_infra_project ON infrastructure_configs(project_id);
CREATE INDEX idx_infra_env ON infrastructure_configs(environment);
```

#### `aws_credentials`
```sql
CREATE TABLE aws_credentials (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID NOT NULL REFERENCES users(id),
    organization_id         UUID REFERENCES organizations(id),
    
    credential_name         VARCHAR(255) NOT NULL,
    aws_account_id          VARCHAR(12) NOT NULL,
    role_arn                VARCHAR(512) NOT NULL,       -- Cross-account role ARN
    external_id             VARCHAR(255),                -- External ID for assume role
    
    -- Validation
    is_validated            BOOLEAN NOT NULL DEFAULT FALSE,
    validated_at            TIMESTAMP WITH TIME ZONE,
    validation_errors       JSONB,
    
    -- Permissions
    available_regions       TEXT[] DEFAULT '{us-east-1}',
    allowed_services        TEXT[],                      -- Granted AWS services
    
    -- Secrets Manager reference (actual credentials stored in Secrets Manager)
    secret_arn              VARCHAR(512) NOT NULL,
    
    is_active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_aws_creds_user ON aws_credentials(user_id);
CREATE UNIQUE INDEX idx_aws_creds_name_user ON aws_credentials(user_id, credential_name);
```

#### `deployments`
```sql
CREATE TABLE deployments (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    infrastructure_config_id UUID REFERENCES infrastructure_configs(id),
    
    -- Deployment info
    deployment_number       INTEGER NOT NULL,
    environment             VARCHAR(50) NOT NULL,
    deployment_strategy     VARCHAR(50) NOT NULL,        -- BLUE_GREEN, ROLLING, CANARY
    
    -- Status tracking
    status                  VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    -- PENDING, INITIALIZING, PROVISIONING, BUILDING, DEPLOYING, 
    -- HEALTH_CHECKING, COMPLETED, FAILED, ROLLING_BACK, ROLLED_BACK
    
    -- Timing
    started_at              TIMESTAMP WITH TIME ZONE,
    completed_at            TIMESTAMP WITH TIME ZONE,
    duration_seconds        INTEGER,
    
    -- Results
    deployment_url          VARCHAR(512),                -- Deployed application URL
    health_check_url        VARCHAR(512),
    terraform_state_key     VARCHAR(512),                -- S3 state file reference
    
    -- Rollback info
    previous_deployment_id  UUID REFERENCES deployments(id),
    rollback_reason         TEXT,
    
    -- Metadata
    triggered_by            UUID REFERENCES users(id),
    metadata                JSONB DEFAULT '{}',
    error_details           JSONB,
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_deployments_project ON deployments(project_id);
CREATE INDEX idx_deployments_status ON deployments(status);
CREATE UNIQUE INDEX idx_deployments_number ON deployments(project_id, deployment_number);
```

#### `deployment_steps`
```sql
CREATE TABLE deployment_steps (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    deployment_id           UUID NOT NULL REFERENCES deployments(id) ON DELETE CASCADE,
    
    step_order              INTEGER NOT NULL,
    step_name               VARCHAR(255) NOT NULL,
    step_type               VARCHAR(100) NOT NULL,
    -- TERRAFORM_INIT, TERRAFORM_PLAN, TERRAFORM_APPLY, 
    -- DOCKER_BUILD, DOCKER_PUSH, ECS_DEPLOY, HEALTH_CHECK,
    -- DNS_UPDATE, CLEANUP
    
    status                  VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    -- PENDING, RUNNING, COMPLETED, FAILED, SKIPPED
    
    -- Execution details
    started_at              TIMESTAMP WITH TIME ZONE,
    completed_at            TIMESTAMP WITH TIME ZONE,
    duration_ms             INTEGER,
    
    -- Output
    output_log              TEXT,
    error_message           TEXT,
    artifacts               JSONB,                      -- Generated files/resources
    
    -- Retry
    retry_count             INTEGER DEFAULT 0,
    max_retries             INTEGER DEFAULT 3,
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_deploy_steps_deployment ON deployment_steps(deployment_id);
CREATE INDEX idx_deploy_steps_order ON deployment_steps(deployment_id, step_order);
```

#### `container_configs`
```sql
CREATE TABLE container_configs (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    service_name            VARCHAR(255) NOT NULL,
    
    -- Dockerfile
    dockerfile_content      TEXT NOT NULL,
    base_image              VARCHAR(255),
    exposed_ports           INTEGER[],
    
    -- ECS Task Definition
    cpu                     INTEGER NOT NULL DEFAULT 256,
    memory                  INTEGER NOT NULL DEFAULT 512,
    environment_variables   JSONB DEFAULT '{}',
    secrets                 JSONB DEFAULT '[]',
    health_check            JSONB,
    
    -- Scaling
    min_instances           INTEGER DEFAULT 1,
    max_instances           INTEGER DEFAULT 10,
    target_cpu_utilization  INTEGER DEFAULT 70,
    
    -- ECR
    ecr_repository_uri      VARCHAR(512),
    image_tag               VARCHAR(255),
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_container_project ON container_configs(project_id);
```

#### `cicd_pipelines`
```sql
CREATE TABLE cicd_pipelines (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    pipeline_type           VARCHAR(50) NOT NULL,        -- CODEPIPELINE, GITHUB_ACTIONS, GITLAB_CI
    pipeline_name           VARCHAR(255) NOT NULL,
    
    -- Configuration
    source_config           JSONB NOT NULL,              -- Source stage config
    build_config            JSONB NOT NULL,              -- Build stage config
    test_config             JSONB,                       -- Test stage config
    security_scan_config    JSONB,                       -- Security scan config
    deploy_config           JSONB NOT NULL,              -- Deploy stage config
    
    -- Generated files
    pipeline_definition     TEXT NOT NULL,               -- Generated YAML/JSON
    buildspec_content       TEXT,                        -- buildspec.yml content
    
    -- Status
    status                  VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    -- DRAFT, VALIDATED, DEPLOYED, ACTIVE, FAILED
    
    pipeline_arn            VARCHAR(512),                -- AWS ARN if deployed
    last_execution_status   VARCHAR(50),
    last_execution_at       TIMESTAMP WITH TIME ZONE,
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cicd_project ON cicd_pipelines(project_id);
```

#### `landing_zone_configs`
```sql
CREATE TABLE landing_zone_configs (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    -- Organization structure
    account_structure       JSONB NOT NULL,              -- OU/Account hierarchy
    
    -- Networking
    network_config          JSONB NOT NULL,
    -- {transit_gateway: true, vpc_cidr_strategy: "...", ...}
    
    -- Security
    security_config         JSONB NOT NULL,
    -- {guardduty: true, security_hub: true, config_rules: [...]}
    
    -- Compliance
    compliance_framework    VARCHAR(50),                 -- HIPAA, PCI_DSS, SOC2, NONE
    
    -- Generated Terraform
    generated_terraform     JSONB,                      -- Map of file paths to content
    
    status                  VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_lz_project ON landing_zone_configs(project_id);
```

#### `cost_estimates`
```sql
CREATE TABLE cost_estimates (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    infrastructure_config_id UUID REFERENCES infrastructure_configs(id),
    
    -- Cost breakdown
    environment             VARCHAR(50) NOT NULL,
    monthly_total           DECIMAL(10,2) NOT NULL,
    annual_total            DECIMAL(12,2) NOT NULL,
    
    -- Per-service breakdown
    service_costs           JSONB NOT NULL,
    -- [{service: "ECS Fargate", monthly: 150.00, details: {...}}, ...]
    
    -- Comparison
    current_monthly_cost    DECIMAL(10,2),              -- Current infrastructure cost
    savings_percentage      DECIMAL(5,2),               -- Estimated savings
    
    -- Assumptions
    assumptions             JSONB,                      -- Cost calculation assumptions
    pricing_date            DATE,                       -- When prices were fetched
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cost_project ON cost_estimates(project_id);
```

#### `artifacts`
```sql
CREATE TABLE artifacts (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    artifact_type           VARCHAR(50) NOT NULL,
    -- TERRAFORM, DOCKERFILE, PIPELINE_YAML, REPORT_PDF, REPORT_HTML,
    -- ARCHITECTURE_DIAGRAM, SOURCE_CODE, BUILDSPEC, APPSPEC
    
    file_name               VARCHAR(255) NOT NULL,
    file_path               VARCHAR(512) NOT NULL,       -- S3 key
    file_size_bytes         BIGINT,
    content_type            VARCHAR(100),
    checksum_sha256         VARCHAR(64),
    
    -- S3 storage
    s3_bucket               VARCHAR(255) NOT NULL,
    s3_key                  VARCHAR(512) NOT NULL,
    
    -- Versioning
    version                 INTEGER NOT NULL DEFAULT 1,
    is_latest               BOOLEAN NOT NULL DEFAULT TRUE,
    
    -- Metadata
    metadata                JSONB DEFAULT '{}',
    generated_by            VARCHAR(100),                -- Service that generated this
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    expires_at              TIMESTAMP WITH TIME ZONE     -- NULL = never expires
);

CREATE INDEX idx_artifacts_project ON artifacts(project_id);
CREATE INDEX idx_artifacts_type ON artifacts(artifact_type);
CREATE INDEX idx_artifacts_latest ON artifacts(project_id, artifact_type, is_latest) 
    WHERE is_latest = TRUE;
```

#### `project_events`
```sql
CREATE TABLE project_events (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id              UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    
    event_type              VARCHAR(100) NOT NULL,
    -- PROJECT_CREATED, ANALYSIS_STARTED, ANALYSIS_COMPLETED,
    -- ASSESSMENT_COMPLETED, ARCHITECTURE_APPROVED, INFRA_PROVISIONED,
    -- DEPLOYMENT_STARTED, DEPLOYMENT_COMPLETED, DEPLOYMENT_FAILED
    
    event_data              JSONB NOT NULL,
    actor_id                UUID REFERENCES users(id),
    
    -- Ordering
    sequence_number         BIGINT NOT NULL,
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_events_project ON project_events(project_id);
CREATE INDEX idx_events_type ON project_events(event_type);
CREATE INDEX idx_events_sequence ON project_events(project_id, sequence_number);
```

#### `audit_logs`
```sql
CREATE TABLE audit_logs (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID REFERENCES users(id),
    organization_id         UUID REFERENCES organizations(id),
    
    action                  VARCHAR(100) NOT NULL,
    resource_type           VARCHAR(100) NOT NULL,
    resource_id             UUID,
    
    -- Change details
    previous_state          JSONB,
    new_state               JSONB,
    
    -- Context
    ip_address              INET,
    user_agent              VARCHAR(512),
    request_id              UUID,
    
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_user ON audit_logs(user_id);
CREATE INDEX idx_audit_resource ON audit_logs(resource_type, resource_id);
CREATE INDEX idx_audit_created ON audit_logs(created_at DESC);

-- Partition by month for performance
-- CREATE TABLE audit_logs (...) PARTITION BY RANGE (created_at);
```

---

## 3. REST API Specification

### 3.1 Base Configuration

```
Base URL: /api/v1
Content-Type: application/json
Authentication: Bearer JWT (Authorization header)
API Versioning: URI path versioning
Rate Limiting: 100 requests/minute per user
```

### 3.2 Authentication Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/auth/login` | Email/password login |
| POST | `/auth/register` | User registration |
| POST | `/auth/refresh` | Refresh access token |
| POST | `/auth/logout` | Invalidate tokens |
| GET | `/auth/oauth2/authorize/{provider}` | OAuth2 redirect |
| GET | `/auth/oauth2/callback/{provider}` | OAuth2 callback |
| GET | `/auth/me` | Current user profile |

#### POST `/auth/login`
```json
// Request
{
  "email": "user@company.com",
  "password": "securePassword123"
}

// Response 200
{
  "access_token": "eyJhbGciOiJSUzI1NiIs...",
  "refresh_token": "dGhpcyBpcyBhIHJlZnJl...",
  "token_type": "Bearer",
  "expires_in": 3600,
  "user": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@company.com",
    "full_name": "John Doe",
    "role": "USER",
    "organization": {
      "id": "...",
      "name": "Acme Corp"
    }
  }
}
```

### 3.3 Project Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/projects` | List user's projects |
| POST | `/projects` | Create new project |
| GET | `/projects/{id}` | Get project details |
| PUT | `/projects/{id}` | Update project |
| DELETE | `/projects/{id}` | Delete project |
| GET | `/projects/{id}/status` | Get project status summary |
| GET | `/projects/{id}/events` | Get project event timeline |

#### POST `/projects`
```json
// Request
{
  "name": "Legacy CRM Modernization",
  "description": "Modernize legacy Java CRM to microservices on AWS",
  "source_type": "GITHUB",
  "repository_url": "https://github.com/acme/legacy-crm",
  "branch": "main",
  "access_token": "ghp_xxxxxxxxxxxx",
  "target_architecture": "MICROSERVICES",
  "migration_strategy": "REFACTOR",
  "target_aws_region": "us-east-1",
  "tags": ["crm", "java", "priority-high"]
}

// Response 201
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Legacy CRM Modernization",
  "status": "CREATED",
  "source_type": "GITHUB",
  "repository_url": "https://github.com/acme/legacy-crm",
  "primary_language": null,
  "target_architecture": "MICROSERVICES",
  "created_at": "2026-07-23T10:30:00Z",
  "owner": {
    "id": "...",
    "full_name": "John Doe"
  }
}
```

#### GET `/projects` (with pagination & filters)
```
GET /projects?page=0&size=20&status=ANALYZING&sort=created_at,desc
```
```json
// Response 200
{
  "content": [
    {
      "id": "...",
      "name": "Legacy CRM",
      "status": "ANALYZING",
      "primary_language": "JAVA",
      "progress_percentage": 45,
      "created_at": "2026-07-23T10:30:00Z",
      "updated_at": "2026-07-23T11:15:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 42,
  "total_pages": 3
}
```

### 3.4 Analysis Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/analysis/{projectId}/start` | Start repository analysis |
| GET | `/analysis/{projectId}/status` | Get analysis status |
| GET | `/analysis/{projectId}/results` | Get all analysis results |
| GET | `/analysis/{projectId}/results/{type}` | Get results by type |
| GET | `/analysis/{projectId}/dependencies` | Get dependency graph |
| GET | `/analysis/{projectId}/metrics` | Get code metrics |

#### POST `/analysis/{projectId}/start`
```json
// Request
{
  "analysis_types": [
    "REPOSITORY_SCAN",
    "DEPENDENCY_ANALYSIS",
    "COMPLEXITY_ANALYSIS",
    "SECURITY_SCAN",
    "API_DISCOVERY",
    "DATABASE_DETECTION"
  ],
  "options": {
    "include_test_files": false,
    "max_file_size_kb": 500,
    "excluded_paths": ["**/node_modules/**", "**/target/**"]
  }
}

// Response 202 (Accepted)
{
  "analysis_id": "...",
  "project_id": "...",
  "status": "RUNNING",
  "types_requested": ["REPOSITORY_SCAN", "DEPENDENCY_ANALYSIS", ...],
  "estimated_duration_seconds": 120,
  "started_at": "2026-07-23T10:31:00Z"
}
```

#### GET `/analysis/{projectId}/results`
```json
// Response 200
{
  "project_id": "...",
  "overall_status": "COMPLETED",
  "results": [
    {
      "type": "REPOSITORY_SCAN",
      "status": "COMPLETED",
      "summary": {
        "total_files": 342,
        "total_lines": 87500,
        "languages": {"Java": 72, "XML": 15, "Properties": 8, "SQL": 5},
        "frameworks_detected": ["Spring Boot 2.7", "Hibernate 5.6", "Maven"],
        "build_system": "Maven",
        "java_version": "11"
      },
      "completed_at": "2026-07-23T10:32:15Z"
    },
    {
      "type": "DEPENDENCY_ANALYSIS",
      "status": "COMPLETED",
      "summary": {
        "total_dependencies": 89,
        "direct_dependencies": 34,
        "transitive_dependencies": 55,
        "vulnerable_dependencies": 7,
        "outdated_dependencies": 23,
        "critical_vulnerabilities": 2
      },
      "dependency_graph": { ... }
    },
    {
      "type": "COMPLEXITY_ANALYSIS",
      "status": "COMPLETED",
      "summary": {
        "average_cyclomatic_complexity": 12.4,
        "max_cyclomatic_complexity": 87,
        "files_above_threshold": 18,
        "hotspots": [
          {"file": "OrderService.java", "complexity": 87, "lines": 1200},
          {"file": "PaymentProcessor.java", "complexity": 65, "lines": 890}
        ]
      }
    }
  ]
}
```

### 3.5 Assessment Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/assessments/{projectId}/generate` | Trigger AI assessment |
| GET | `/assessments/{projectId}` | Get assessment results |
| GET | `/assessments/{projectId}/scores` | Get score breakdown |
| GET | `/assessments/{projectId}/recommendations` | Get recommendations |

#### GET `/assessments/{projectId}`
```json
// Response 200
{
  "id": "...",
  "project_id": "...",
  "status": "COMPLETED",
  "overall_score": 5.8,
  "scores": {
    "complexity": 4.2,
    "maintainability": 6.1,
    "security": 5.5,
    "cloud_readiness": 3.8,
    "test_coverage": 4.0
  },
  "estimated_effort": {
    "days": 45,
    "complexity": "HIGH",
    "team_size_recommended": 4
  },
  "strengths": [
    "Well-structured service layer",
    "Consistent naming conventions",
    "Database access abstraction via JPA"
  ],
  "weaknesses": [
    "Tight coupling between modules",
    "Hardcoded configuration values",
    "No containerization support",
    "Stateful session management"
  ],
  "risks": [
    {
      "severity": "HIGH",
      "category": "SECURITY",
      "description": "7 known CVEs in dependencies",
      "mitigation": "Upgrade Spring Boot to 3.x, update Jackson"
    },
    {
      "severity": "MEDIUM",
      "category": "DATA",
      "description": "Direct SQL queries bypass ORM caching",
      "mitigation": "Refactor to use Spring Data JPA projections"
    }
  ],
  "recommendations": [
    {
      "priority": 1,
      "category": "ARCHITECTURE",
      "title": "Decompose into bounded contexts",
      "description": "Split monolith along domain boundaries: Orders, Customers, Payments",
      "effort": "HIGH",
      "impact": "HIGH"
    }
  ],
  "ai_metadata": {
    "model": "anthropic.claude-3-sonnet-20240229-v1:0",
    "confidence": 0.87,
    "tokens_used": 15420
  }
}
```

### 3.6 Architecture Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/architecture/{projectId}/recommend` | Generate recommendations |
| GET | `/architecture/{projectId}` | Get architecture plan |
| PUT | `/architecture/{projectId}/approve` | Approve architecture |
| GET | `/architecture/{projectId}/diagram` | Get architecture diagram |

#### GET `/architecture/{projectId}`
```json
// Response 200
{
  "id": "...",
  "project_id": "...",
  "status": "PENDING_APPROVAL",
  "current_architecture": {
    "type": "MONOLITH",
    "components": ["OrderModule", "CustomerModule", "PaymentModule", "NotificationModule"],
    "database": "Single PostgreSQL",
    "communication": "In-process method calls"
  },
  "target_architecture": {
    "type": "MICROSERVICES",
    "services": [
      {
        "name": "order-service",
        "responsibilities": ["Order management", "Order lifecycle"],
        "database": "DynamoDB",
        "apis": ["/orders", "/orders/{id}"],
        "events_published": ["OrderCreated", "OrderUpdated"],
        "events_consumed": ["PaymentCompleted"]
      },
      {
        "name": "customer-service",
        "responsibilities": ["Customer profiles", "Preferences"],
        "database": "Aurora PostgreSQL",
        "apis": ["/customers", "/customers/{id}"],
        "events_published": ["CustomerCreated"],
        "events_consumed": []
      },
      {
        "name": "payment-service",
        "responsibilities": ["Payment processing", "Refunds"],
        "database": "Aurora PostgreSQL",
        "apis": ["/payments", "/payments/{id}"],
        "events_published": ["PaymentCompleted", "PaymentFailed"],
        "events_consumed": ["OrderCreated"]
      }
    ],
    "aws_services": {
      "compute": "ECS Fargate",
      "database": ["Aurora PostgreSQL", "DynamoDB"],
      "messaging": "Amazon SQS + EventBridge",
      "api_gateway": "Amazon API Gateway",
      "cache": "ElastiCache Redis",
      "cdn": "CloudFront",
      "monitoring": "CloudWatch + X-Ray"
    }
  },
  "migration_phases": [
    {
      "phase": 1,
      "name": "Strangler Fig - Customer Service",
      "duration_weeks": 3,
      "description": "Extract customer domain as first independent service"
    },
    {
      "phase": 2,
      "name": "Strangler Fig - Payment Service",
      "duration_weeks": 4,
      "description": "Extract payment processing with event-driven communication"
    },
    {
      "phase": 3,
      "name": "Order Service & Decommission Monolith",
      "duration_weeks": 5,
      "description": "Migrate remaining order logic and decommission monolith"
    }
  ]
}
```

### 3.7 Infrastructure Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/infrastructure/{projectId}/generate` | Generate Terraform |
| GET | `/infrastructure/{projectId}` | Get infrastructure config |
| PUT | `/infrastructure/{projectId}` | Update infrastructure config |
| POST | `/infrastructure/{projectId}/validate` | Validate Terraform |
| POST | `/infrastructure/{projectId}/plan` | Run terraform plan |
| GET | `/infrastructure/{projectId}/cost` | Get cost estimate |

### 3.8 Deployment Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/deployments/{projectId}/deploy` | Start deployment |
| GET | `/deployments/{projectId}/status` | Get deployment status |
| GET | `/deployments/{projectId}/steps` | Get deployment steps |
| POST | `/deployments/{projectId}/rollback` | Trigger rollback |
| GET | `/deployments/{projectId}/history` | Deployment history |
| GET | `/deployments/{projectId}/logs` | Get deployment logs |

#### POST `/deployments/{projectId}/deploy`
```json
// Request
{
  "environment": "dev",
  "strategy": "BLUE_GREEN",
  "infrastructure_config_id": "...",
  "auto_rollback": true,
  "health_check_config": {
    "path": "/actuator/health",
    "interval_seconds": 30,
    "timeout_seconds": 5,
    "healthy_threshold": 3
  },
  "notifications": {
    "webhook_url": "https://hooks.slack.com/...",
    "notify_on": ["STARTED", "COMPLETED", "FAILED"]
  }
}

// Response 202
{
  "deployment_id": "...",
  "deployment_number": 5,
  "status": "INITIALIZING",
  "steps": [
    {"order": 1, "name": "Initialize Terraform", "status": "PENDING"},
    {"order": 2, "name": "Terraform Plan", "status": "PENDING"},
    {"order": 3, "name": "Terraform Apply", "status": "PENDING"},
    {"order": 4, "name": "Build Docker Image", "status": "PENDING"},
    {"order": 5, "name": "Push to ECR", "status": "PENDING"},
    {"order": 6, "name": "Deploy ECS Service", "status": "PENDING"},
    {"order": 7, "name": "Health Check", "status": "PENDING"},
    {"order": 8, "name": "DNS Cutover", "status": "PENDING"},
    {"order": 9, "name": "Cleanup Old Resources", "status": "PENDING"}
  ],
  "estimated_duration_minutes": 15,
  "websocket_topic": "/topic/deployments/550e8400..."
}
```

### 3.9 Containerization Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/containerization/{projectId}/generate` | Generate Dockerfiles |
| GET | `/containerization/{projectId}` | Get container configs |
| PUT | `/containerization/{projectId}/{serviceId}` | Update container config |
| POST | `/containerization/{projectId}/validate` | Validate Dockerfiles |

### 3.10 CI/CD Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/cicd/{projectId}/generate` | Generate pipeline |
| GET | `/cicd/{projectId}` | Get pipeline config |
| PUT | `/cicd/{projectId}` | Update pipeline config |
| POST | `/cicd/{projectId}/deploy` | Deploy pipeline to AWS |
| GET | `/cicd/{projectId}/executions` | Get pipeline executions |

### 3.11 Landing Zone Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/landing-zone/{projectId}/configure` | Configure landing zone |
| GET | `/landing-zone/{projectId}` | Get landing zone config |
| POST | `/landing-zone/{projectId}/provision` | Provision landing zone |
| GET | `/landing-zone/{projectId}/status` | Provisioning status |

### 3.12 Report Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/reports/{projectId}/generate` | Generate report |
| GET | `/reports/{projectId}` | List project reports |
| GET | `/reports/{projectId}/{reportId}` | Get specific report |
| GET | `/reports/{projectId}/{reportId}/download` | Download report file |

### 3.13 Cost Estimation Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/cost/{projectId}/estimate` | Generate cost estimate |
| GET | `/cost/{projectId}` | Get cost breakdown |
| GET | `/cost/{projectId}/comparison` | Compare current vs. target |
| PUT | `/cost/{projectId}/parameters` | Update sizing parameters |

### 3.14 Download Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/downloads/{projectId}/artifacts` | List downloadable artifacts |
| GET | `/downloads/{projectId}/artifacts/{id}` | Download artifact |
| POST | `/downloads/{projectId}/bundle` | Create ZIP bundle |
| GET | `/downloads/{projectId}/bundle/{bundleId}` | Download bundle |

### 3.15 AWS Credentials Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/aws-credentials` | Add AWS credentials |
| GET | `/aws-credentials` | List credentials |
| PUT | `/aws-credentials/{id}` | Update credentials |
| DELETE | `/aws-credentials/{id}` | Remove credentials |
| POST | `/aws-credentials/{id}/validate` | Validate permissions |

### 3.16 Log Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/logs/{projectId}` | Get project logs |
| GET | `/logs/{projectId}/stream` | SSE log stream |
| GET | `/logs/{projectId}/deployment/{deployId}` | Deployment logs |
| GET | `/logs/{projectId}/search` | Search logs |

### 3.17 WebSocket Topics (STOMP over WebSocket)

```
/ws                                        # WebSocket handshake endpoint

/topic/projects/{projectId}/status         # Project status updates
/topic/projects/{projectId}/analysis       # Analysis progress
/topic/projects/{projectId}/deployment     # Deployment step updates
/topic/projects/{projectId}/logs           # Real-time log streaming
/user/queue/notifications                  # User-specific notifications
```

---

## 4. Class Diagrams

### 4.1 Backend - Domain Model

```
┌─────────────────────────────────────────────────────────────────────────┐
│                           DOMAIN MODEL                                   │
└─────────────────────────────────────────────────────────────────────────┘

┌───────────────────────┐         ┌───────────────────────┐
│     «entity»          │         │     «entity»          │
│       User            │         │    Organization       │
├───────────────────────┤         ├───────────────────────┤
│ - id: UUID            │    N:1  │ - id: UUID            │
│ - email: String       │────────▶│ - name: String        │
│ - fullName: String    │         │ - slug: String        │
│ - role: UserRole      │         │ - planTier: PlanTier  │
│ - oauthProvider: Str  │         │ - maxProjects: int    │
│ - isActive: boolean   │         │ - settings: JsonNode  │
└───────────────────────┘         └───────────────────────┘
         │
         │ 1:N
         ▼
┌───────────────────────────────┐
│        «entity»               │
│         Project               │
├───────────────────────────────┤
│ - id: UUID                    │
│ - name: String                │
│ - description: String         │
│ - status: ProjectStatus       │
│ - sourceType: SourceType      │
│ - repositoryUrl: String       │
│ - branch: String              │
│ - primaryLanguage: Language    │
│ - framework: String           │
│ - targetArchitecture: ArchType│
│ - migrationStrategy: Strategy │
│ - targetAwsRegion: String     │
│ - metadata: JsonNode          │
├───────────────────────────────┤
│ + startAnalysis(): void       │
│ + getProgress(): int          │
│ + transitionTo(status): void  │
└───────────────────────────────┘
     │           │            │
     │1:N        │1:N         │1:N
     ▼           ▼            ▼
┌──────────┐ ┌──────────┐ ┌──────────────────┐
│Analysis  │ │Assessment│ │ArchRecommendation│
│Result    │ │          │ │                  │
├──────────┤ ├──────────┤ ├──────────────────┤
│- type    │ │- overall │ │- currentArch     │
│- status  │ │  Score   │ │- targetArch      │
│- metrics │ │- scores  │ │- serviceDecomp   │
│- findings│ │- risks   │ │- migrationPhases │
└──────────┘ │- effort  │ │- awsServices     │
             └──────────┘ └──────────────────┘
```

### 4.2 Backend - Service Layer

```
┌─────────────────────────────────────────────────────────────────────────┐
│                          SERVICE LAYER                                    │
└─────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────┐
│      «interface»                     │
│   ProjectService                     │
├─────────────────────────────────────┤
│ + createProject(req): ProjectResp   │
│ + getProject(id): ProjectResp       │
│ + listProjects(filter): Page<>      │
│ + updateProject(id, req): Response  │
│ + deleteProject(id): void           │
│ + getProjectStatus(id): StatusResp  │
└─────────────────────────────────────┘
                 △
                 │ implements
┌─────────────────────────────────────┐
│       ProjectServiceImpl             │
├─────────────────────────────────────┤
│ - projectRepository                  │
│ - eventPublisher                     │
│ - projectMapper                      │
│ - analysisService                    │
├─────────────────────────────────────┤
│ + createProject(req): ProjectResp   │
│ + transitionState(id, state): void  │
│ - validateStateTransition(): bool   │
│ - publishEvent(event): void         │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│      «interface»                     │
│  RepositoryAnalysisService           │
├─────────────────────────────────────┤
│ + startAnalysis(projId, req): Resp  │
│ + getStatus(projId): StatusResp     │
│ + getResults(projId): AnalysisResp  │
│ + getDependencies(projId): Graph    │
└─────────────────────────────────────┘
                 △
                 │ implements
┌─────────────────────────────────────┐
│  RepositoryAnalysisServiceImpl       │
├─────────────────────────────────────┤
│ - analysisResultRepository           │
│ - analyzerClientFactory              │ ──▶ gRPC clients to analyzers
│ - eventPublisher                     │
│ - asyncExecutor                      │
├─────────────────────────────────────┤
│ + startAnalysis(projId, req): Resp  │
│ - cloneRepository(url, token): Path │
│ - detectLanguage(path): Language    │
│ - invokeAnalyzer(lang, path): Res   │
│ - aggregateResults(results): Resp   │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│      «interface»                     │
│  DeploymentOrchestrationService      │
├─────────────────────────────────────┤
│ + startDeployment(req): DeployResp  │
│ + getStatus(deployId): StatusResp   │
│ + rollback(deployId): void          │
│ + getSteps(deployId): List<Step>    │
└─────────────────────────────────────┘
                 △
                 │ implements
┌─────────────────────────────────────┐
│  DeploymentOrchestrationServiceImpl  │
├─────────────────────────────────────┤
│ - deploymentRepository               │
│ - stepExecutorFactory                │
│ - healthChecker                      │
│ - rollbackManager                    │
│ - notificationService                │
│ - eventPublisher                     │
├─────────────────────────────────────┤
│ + startDeployment(req): DeployResp  │
│ - executeStep(step): StepResult     │
│ - handleFailure(deploy, step): void │
│ - performRollback(deploy): void     │
│ - notifyStatus(deploy): void        │
└─────────────────────────────────────┘
```

### 4.3 AI Service - Class Structure

```
┌─────────────────────────────────────────────────────────────────────────┐
│                       AI SERVICE CLASSES                                  │
└─────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────┐
│        BedrockClient                 │
├─────────────────────────────────────┤
│ - client: boto3.client              │
│ - model_id: str                     │
│ - max_tokens: int                   │
│ - temperature: float                │
├─────────────────────────────────────┤
│ + invoke(prompt, params): Response  │
│ + invoke_stream(prompt): Iterator   │
│ + count_tokens(text): int           │
│ - _build_request(prompt): dict      │
│ - _parse_response(raw): Response    │
└─────────────────────────────────────┘
          │
          │ used by
          ▼
┌─────────────────────────────────────┐
│        AssessmentChain               │
├─────────────────────────────────────┤
│ - bedrock_client: BedrockClient     │
│ - prompt_manager: PromptManager     │
│ - response_parser: ResponseParser   │
├─────────────────────────────────────┤
│ + assess(code_analysis): Assessment │
│ - _build_context(analysis): str     │
│ - _score_complexity(metrics): float │
│ - _identify_risks(findings): list   │
│ - _generate_recommendations(): list │
│ - _validate_output(response): bool  │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│       ArchitectureChain              │
├─────────────────────────────────────┤
│ - bedrock_client: BedrockClient     │
│ - prompt_manager: PromptManager     │
│ - pattern_detector: PatternDetector │
├─────────────────────────────────────┤
│ + recommend(assessment): ArchPlan   │
│ - _analyze_boundaries(): list       │
│ - _suggest_decomposition(): list    │
│ - _map_aws_services(): dict         │
│ - _plan_migration_phases(): list    │
│ - _estimate_effort(): Estimate      │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│        PromptManager                 │
├─────────────────────────────────────┤
│ - template_dir: Path                │
│ - jinja_env: Environment            │
│ - few_shot_examples: dict           │
├─────────────────────────────────────┤
│ + render(template, context): str    │
│ + get_system_prompt(task): str      │
│ + add_few_shot(template, ex): str   │
│ - _load_template(name): Template    │
│ - _truncate_context(ctx, max): str  │
└─────────────────────────────────────┘
```

### 4.4 Deployment Engine - Class Structure

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    DEPLOYMENT ENGINE CLASSES                              │
└─────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────┐
│      DeploymentOrchestrator          │
├─────────────────────────────────────┤
│ - step_executor: StepExecutor       │
│ - health_checker: HealthChecker     │
│ - rollback_mgr: RollbackManager    │
│ - notifier: Notifier                │
│ - state_store: StateStore           │
├─────────────────────────────────────┤
│ + execute(plan: DeployPlan): Result │
│ + cancel(deploy_id): void           │
│ + resume(deploy_id): Result         │
│ - _execute_steps(steps): list       │
│ - _handle_failure(step, err): void  │
│ - _checkpoint(state): void          │
└─────────────────────────────────────┘
          │
          │ delegates to
          ▼
┌─────────────────────────────────────┐        ┌──────────────────────┐
│      «abstract» StepExecutor         │        │   TerraformRunner    │
├─────────────────────────────────────┤        ├──────────────────────┤
│ + execute(step: Step): StepResult   │◀───────│ - workspace: Path    │
│ + rollback(step: Step): void        │        │ - backend_config     │
│ + validate(step: Step): bool        │        ├──────────────────────┤
└─────────────────────────────────────┘        │ + init(): Result     │
          △                                    │ + plan(): PlanResult │
          │                                    │ + apply(): Result    │
          ├─────────────────────────┐          │ + destroy(): Result  │
          │                         │          └──────────────────────┘
┌─────────────────────┐  ┌─────────────────────┐
│   DockerBuilder      │  │   ECSDeployer        │
├─────────────────────┤  ├─────────────────────┤
│ - ecr_client        │  │ - ecs_client         │
│ - docker_client     │  │ - lb_client          │
├─────────────────────┤  ├─────────────────────┤
│ + build(ctx): Image │  │ + deploy(svc): Res   │
│ + push(img): URI    │  │ + wait_stable(): bool│
│ + tag(img, t): void │  │ + rollback(): void   │
└─────────────────────┘  └─────────────────────┘

┌─────────────────────────────────────┐
│       RollbackManager                │
├─────────────────────────────────────┤
│ - completed_steps: list[Step]       │
│ - state_snapshots: dict             │
├─────────────────────────────────────┤
│ + register_step(step, snapshot)     │
│ + rollback_all(): RollbackResult    │
│ + rollback_to(step_idx): Result     │
│ - _reverse_step(step): void         │
│ - _restore_snapshot(snapshot): void │
└─────────────────────────────────────┘
```

### 4.5 Analyzer - Class Structure

```
┌─────────────────────────────────────────────────────────────────────────┐
│                       ANALYZER CLASSES                                    │
└─────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────┐
│    «abstract» BaseAnalyzer           │
├─────────────────────────────────────┤
│ - source_path: Path                 │
│ - config: AnalyzerConfig            │
│ - metrics: MetricsCollector         │
├─────────────────────────────────────┤
│ + analyze(path): AnalysisReport     │
│ + scan_files(): FileInventory       │
│ + detect_framework(): Framework     │
│ + extract_dependencies(): DepGraph  │
│ + calculate_complexity(): Metrics   │
│ + discover_apis(): APIInventory     │
│ + detect_databases(): list[DBInfo]  │
│ # parse_file(file): AST             │  ← abstract
│ # get_dependency_file(): str        │  ← abstract
└─────────────────────────────────────┘
          △
          │
    ┌─────┴─────────────────────┐
    │                           │
┌──────────────────┐  ┌──────────────────────┐
│  JavaAnalyzer    │  │  DotNetAnalyzer       │
├──────────────────┤  ├──────────────────────┤
│ - javaParser     │  │ - roslynWorkspace    │
│ - mavenResolver  │  │ - nugetResolver      │
├──────────────────┤  ├──────────────────────┤
│ # parse_file()   │  │ # parse_file()       │
│ + scan_spring()  │  │ + scan_aspnet()      │
│ + detect_j2ee()  │  │ + detect_wcf()       │
│ + analyze_pom()  │  │ + analyze_csproj()   │
└──────────────────┘  └──────────────────────┘
```

---

## 5. Sequence Diagrams

### 5.1 Repository Analysis Flow

```
┌──────┐    ┌────────┐    ┌────────┐    ┌──────────┐    ┌─────────┐    ┌────┐
│Client│    │Backend │    │  Git   │    │ Analyzer │    │AI Service│    │ DB │
└──┬───┘    └───┬────┘    └───┬────┘    └────┬─────┘    └────┬────┘    └─┬──┘
   │            │             │              │               │           │
   │ POST /analysis/{id}/start               │               │           │
   │──────────▶│             │              │               │           │
   │            │             │              │               │           │
   │            │ Save analysis_result (PENDING)             │           │
   │            │─────────────────────────────────────────────────────▶│
   │            │             │              │               │           │
   │  202 Accepted (analysis_id)            │               │           │
   │◀──────────│             │              │               │           │
   │            │             │              │               │           │
   │            │ [async] Clone repository   │               │           │
   │            │────────────▶│              │               │           │
   │            │             │              │               │           │
   │            │  Repository files          │               │           │
   │            │◀────────────│              │               │           │
   │            │             │              │               │           │
   │            │ Update status → RUNNING    │               │           │
   │            │─────────────────────────────────────────────────────▶│
   │            │             │              │               │           │
   │            │ Detect primary language     │               │           │
   │            │─────┐      │              │               │           │
   │            │     │ (inspect files)      │               │           │
   │            │◀────┘      │              │               │           │
   │            │             │              │               │           │
   │            │ Invoke language-specific analyzer           │           │
   │            │────────────────────────────▶│               │           │
   │            │             │              │               │           │
   │            │             │   Parse AST, extract deps    │           │
   │            │             │   Calculate complexity       │           │
   │            │             │   Discover APIs              │           │
   │            │             │              │               │           │
   │            │  Analysis results (metrics, deps, APIs)    │           │
   │            │◀───────────────────────────│               │           │
   │            │             │              │               │           │
   │            │ Store results              │               │           │
   │            │─────────────────────────────────────────────────────▶│
   │            │             │              │               │           │
   │            │ Publish AnalysisCompletedEvent              │           │
   │            │─────────────────────────────────────────▶│           │
   │            │             │              │               │           │
   │  WebSocket: analysis complete           │               │           │
   │◀──────────│             │              │               │           │
   │            │             │              │               │           │
```

### 5.2 AI Assessment Flow

```
┌──────┐    ┌────────┐    ┌────────────┐    ┌─────────┐    ┌────────┐    ┌────┐
│Client│    │Backend │    │  AI Svc    │    │ Bedrock │    │ Report │    │ DB │
└──┬───┘    └───┬────┘    └─────┬──────┘    └────┬────┘    └───┬────┘    └─┬──┘
   │            │               │                │             │           │
   │ POST /assessments/{id}/generate             │             │           │
   │──────────▶│               │                │             │           │
   │            │               │                │             │           │
   │            │ Fetch analysis results from DB │             │           │
   │            │──────────────────────────────────────────────────────▶│
   │            │               │                │             │           │
   │            │◀─────────────────────────────────────────────────────│
   │            │               │                │             │           │
   │            │ POST /ai/assess (analysis_data)│             │           │
   │            │──────────────▶│                │             │           │
   │            │               │                │             │           │
   │  202 Accepted              │                │             │           │
   │◀──────────│               │                │             │           │
   │            │               │                │             │           │
   │            │               │ Build prompt context         │           │
   │            │               │───┐            │             │           │
   │            │               │   │ Render template          │           │
   │            │               │   │ Add few-shot examples    │           │
   │            │               │◀──┘            │             │           │
   │            │               │                │             │           │
   │            │               │ InvokeModel (Claude)         │           │
   │            │               │───────────────▶│             │           │
   │            │               │                │             │           │
   │            │               │                │ LLM processing
   │            │               │                │───┐         │           │
   │            │               │                │   │         │           │
   │            │               │                │◀──┘         │           │
   │            │               │                │             │           │
   │            │               │ Structured response          │           │
   │            │               │◀───────────────│             │           │
   │            │               │                │             │           │
   │            │               │ Validate & parse response    │           │
   │            │               │───┐            │             │           │
   │            │               │   │ Score validation         │           │
   │            │               │   │ Schema compliance        │           │
   │            │               │◀──┘            │             │           │
   │            │               │                │             │           │
   │            │ Assessment result              │             │           │
   │            │◀──────────────│                │             │           │
   │            │               │                │             │           │
   │            │ Save assessment to DB          │             │           │
   │            │──────────────────────────────────────────────────────▶│
   │            │               │                │             │           │
   │            │ Trigger report generation      │             │           │
   │            │──────────────────────────────────────────▶│           │
   │            │               │                │             │           │
   │            │ Publish AssessmentCompletedEvent│             │           │
   │            │               │                │             │           │
   │  WebSocket: assessment ready               │             │           │
   │◀──────────│               │                │             │           │
   │            │               │                │             │           │
```

### 5.3 Infrastructure Deployment Flow

```
┌──────┐   ┌────────┐   ┌──────────┐   ┌──────────┐   ┌─────────┐   ┌─────┐
│Client│   │Backend │   │Deploy Eng│   │ TF Gen   │   │  AWS    │   │ DB  │
└──┬───┘   └───┬────┘   └────┬─────┘   └────┬─────┘   └────┬────┘   └──┬──┘
   │           │              │              │              │           │
   │ POST /deployments/{id}/deploy           │              │           │
   │──────────▶│              │              │              │           │
   │           │              │              │              │           │
   │           │ Validate project state & credentials       │           │
   │           │──────────────────────────────────────────────────────▶│
   │           │              │              │              │           │
   │           │ Create deployment record (INITIALIZING)    │           │
   │           │──────────────────────────────────────────────────────▶│
   │           │              │              │              │           │
   │ 202 Accepted (deployment_id, ws topic)  │              │           │
   │◀──────────│              │              │              │           │
   │           │              │              │              │           │
   │           │ Dispatch to deployment engine│              │           │
   │           │─────────────▶│              │              │           │
   │           │              │              │              │           │
   │           │              │ Step 1: Get Terraform code  │           │
   │           │              │─────────────▶│              │           │
   │           │              │              │              │           │
   │           │              │ Generated .tf files         │           │
   │           │              │◀─────────────│              │           │
   │           │              │              │              │           │
   │  WS: Step 1 RUNNING     │              │              │           │
   │◀──────────│◀─────────────│              │              │           │
   │           │              │              │              │           │
   │           │              │ Step 2: terraform init      │           │
   │           │              │─────────────────────────────▶│           │
   │           │              │              │              │           │
   │  WS: Step 2 RUNNING     │              │              │           │
   │◀──────────│◀─────────────│              │              │           │
   │           │              │              │              │           │
   │           │              │ Step 3: terraform plan      │           │
   │           │              │─────────────────────────────▶│           │
   │           │              │              │    Plan output│           │
   │           │              │◀─────────────────────────────│           │
   │           │              │              │              │           │
   │  WS: Step 3 COMPLETED (plan summary)   │              │           │
   │◀──────────│◀─────────────│              │              │           │
   │           │              │              │              │           │
   │           │              │ Step 4: terraform apply     │           │
   │           │              │─────────────────────────────▶│           │
   │           │              │              │    Resources │           │
   │           │              │              │    created   │           │
   │           │              │◀─────────────────────────────│           │
   │           │              │              │              │           │
   │  WS: Step 4 COMPLETED   │              │              │           │
   │◀──────────│◀─────────────│              │              │           │
   │           │              │              │              │           │
   │           │              │ Step 5: Build Docker image  │           │
   │           │              │─────────────────────────────▶│ (ECR)    │
   │           │              │              │              │           │
   │           │              │ Step 6: Deploy ECS service  │           │
   │           │              │─────────────────────────────▶│ (ECS)    │
   │           │              │              │              │           │
   │           │              │ Step 7: Health check        │           │
   │           │              │─────────────────────────────▶│           │
   │           │              │              │    200 OK    │           │
   │           │              │◀─────────────────────────────│           │
   │           │              │              │              │           │
   │           │              │ Step 8: DNS cutover (R53)   │           │
   │           │              │─────────────────────────────▶│           │
   │           │              │              │              │           │
   │           │              │ Update deployment → COMPLETED│           │
   │           │              │─────────────────────────────────────────▶│
   │           │              │              │              │           │
   │  WS: Deployment COMPLETED (URL)        │              │           │
   │◀──────────│◀─────────────│              │              │           │
   │           │              │              │              │           │
```

### 5.4 Modernization Flow (End-to-End)

```
┌──────┐  ┌────────┐  ┌──────────┐  ┌────────┐  ┌──────────┐  ┌────────┐
│Client│  │Backend │  │Mod Engine│  │AI Svc  │  │TF Gen    │  │CI/CD   │
└──┬───┘  └───┬────┘  └────┬─────┘  └───┬────┘  └────┬─────┘  └───┬────┘
   │          │             │            │            │            │
   │ User approves architecture recommendation       │            │
   │─────────▶│             │            │            │            │
   │          │             │            │            │            │
   │          │ Trigger modernization    │            │            │
   │          │────────────▶│            │            │            │
   │          │             │            │            │            │
   │          │             │ Request code transformation           │
   │          │             │───────────▶│            │            │
   │          │             │            │            │            │
   │          │             │ AI-generated service code             │
   │          │             │◀───────────│            │            │
   │          │             │            │            │            │
   │          │             │ Apply transformation templates       │
   │          │             │───┐        │            │            │
   │          │             │   │ Generate Spring Boot services    │
   │          │             │   │ Generate Dockerfiles             │
   │          │             │   │ Generate docker-compose          │
   │          │             │   │ Externalize configuration        │
   │          │             │◀──┘        │            │            │
   │          │             │            │            │            │
   │          │ Modernized code artifacts│            │            │
   │          │◀────────────│            │            │            │
   │          │             │            │            │            │
   │  WS: Code transformation complete  │            │            │
   │◀─────────│             │            │            │            │
   │          │             │            │            │            │
   │          │ Generate infrastructure  │            │            │
   │          │──────────────────────────────────────▶│            │
   │          │             │            │            │            │
   │          │ Terraform modules        │            │            │
   │          │◀─────────────────────────────────────│            │
   │          │             │            │            │            │
   │          │ Generate CI/CD pipeline  │            │            │
   │          │───────────────────────────────────────────────────▶│
   │          │             │            │            │            │
   │          │ Pipeline YAML            │            │            │
   │          │◀──────────────────────────────────────────────────│
   │          │             │            │            │            │
   │          │ Store all artifacts in S3│            │            │
   │          │───┐         │            │            │            │
   │          │   │         │            │            │            │
   │          │◀──┘         │            │            │            │
   │          │             │            │            │            │
   │  WS: All artifacts ready for download/deploy    │            │
   │◀─────────│             │            │            │            │
   │          │             │            │            │            │
```

---

## 6. State Machine

### 6.1 Project Lifecycle States

```
                              ┌──────────────────────────────────────────────┐
                              │         PROJECT STATE MACHINE                 │
                              └──────────────────────────────────────────────┘

                                         ┌─────────┐
                                         │ CREATED │
                                         └────┬────┘
                                              │
                                    startAnalysis()
                                              │
                                              ▼
                                       ┌───────────┐
                              ┌───────▶│ ANALYZING │◀─── retryAnalysis()
                              │        └─────┬─────┘
                              │              │
                              │    analysisComplete()
                              │              │
                              │              ▼
                              │        ┌───────────┐
                              │        │ ANALYZED  │
                              │        └─────┬─────┘
                              │              │
                              │    startAssessment()
                              │              │
                              │              ▼
                              │       ┌──────────┐
                              │       │ASSESSING │
                              │       └─────┬────┘
                              │             │
                              │   assessmentComplete()
                              │             │
                              │             ▼
                              │       ┌──────────┐
              reanalyze()     │       │ ASSESSED │
              ────────────────┘       └─────┬────┘
                                            │
                                  approveArchitecture()
                                            │
                                            ▼
                                     ┌──────────┐
                                     │ PLANNING │
                                     └─────┬────┘
                                           │
                                 planApproved()
                                           │
                                           ▼
                                   ┌──────────────┐
                                   │ PROVISIONING │──── provisionFailed() ──▶ ┌────────┐
                                   └──────┬───────┘                          │ FAILED │
                                          │                                  └────────┘
                                provisioned()                                     ▲
                                          │                                       │
                                          ▼                                       │
                                    ┌───────────┐                                 │
                                    │ DEPLOYING │──── deployFailed() ──────────────┘
                                    └─────┬─────┘
                                          │                    ┌──────────────┐
                                deployComplete()               │ ROLLING_BACK │
                                          │                    └──────┬───────┘
                                          ▼                           │
                                    ┌──────────┐              rollbackComplete()
                                    │ DEPLOYED │                      │
                                    └─────┬────┘                      ▼
                                          │                    ┌─────────────┐
                                   archive()                   │ ROLLED_BACK │
                                          │                    └─────────────┘
                                          ▼
                                    ┌──────────┐
                                    │ ARCHIVED │
                                    └──────────┘
```

### 6.2 Deployment States

```
┌─────────┐    init()     ┌──────────────┐   provision()  ┌──────────────┐
│ PENDING │──────────────▶│INITIALIZING  │──────────────▶│ PROVISIONING │
└─────────┘               └──────────────┘               └──────┬───────┘
                                                                │
                                                         provisioned()
                                                                │
                                                                ▼
┌───────────┐  stable()   ┌────────────────┐   deployed() ┌───────────┐
│ COMPLETED │◀────────────│HEALTH_CHECKING │◀─────────────│ DEPLOYING │
└───────────┘             └───────┬────────┘              └─────┬─────┘
                                  │                             │
                           unhealthy()                    deployFail()
                                  │                             │
                                  ▼                             ▼
                          ┌──────────────┐              ┌────────┐
                          │ROLLING_BACK  │◀─────────────│ FAILED │
                          └──────┬───────┘              └────────┘
                                 │
                          rolledBack()
                                 │
                                 ▼
                          ┌─────────────┐
                          │ ROLLED_BACK │
                          └─────────────┘
```

### 6.3 State Transition Rules

```java
// ProjectStatus.java
public enum ProjectStatus {
    CREATED,
    ANALYZING,
    ANALYZED,
    ASSESSING,
    ASSESSED,
    PLANNING,
    PROVISIONING,
    DEPLOYING,
    DEPLOYED,
    FAILED,
    ROLLING_BACK,
    ROLLED_BACK,
    ARCHIVED;

    private static final Map<ProjectStatus, Set<ProjectStatus>> TRANSITIONS = Map.ofEntries(
        Map.entry(CREATED,       Set.of(ANALYZING)),
        Map.entry(ANALYZING,     Set.of(ANALYZED, FAILED)),
        Map.entry(ANALYZED,      Set.of(ASSESSING, ANALYZING)),  // allow re-analysis
        Map.entry(ASSESSING,     Set.of(ASSESSED, FAILED)),
        Map.entry(ASSESSED,      Set.of(PLANNING, ANALYZING)),   // allow re-analysis
        Map.entry(PLANNING,      Set.of(PROVISIONING, ASSESSED)),
        Map.entry(PROVISIONING,  Set.of(DEPLOYING, FAILED)),
        Map.entry(DEPLOYING,     Set.of(DEPLOYED, FAILED, ROLLING_BACK)),
        Map.entry(DEPLOYED,      Set.of(DEPLOYING, ARCHIVED)),   // redeploy
        Map.entry(FAILED,        Set.of(ANALYZING, PROVISIONING, DEPLOYING)),
        Map.entry(ROLLING_BACK,  Set.of(ROLLED_BACK, FAILED)),
        Map.entry(ROLLED_BACK,   Set.of(DEPLOYING, ARCHIVED)),
        Map.entry(ARCHIVED,      Set.of())                       // terminal
    );

    public boolean canTransitionTo(ProjectStatus target) {
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }
}
```

---

## 7. Error Handling Strategy

### 7.1 Error Response Format

```json
{
  "error": {
    "code": "DEPLOYMENT_FAILED",
    "message": "Terraform apply failed: resource limit exceeded",
    "details": {
      "step": "TERRAFORM_APPLY",
      "resource": "aws_ecs_service.main",
      "aws_error_code": "ServiceLimitExceededException",
      "suggestion": "Request a service quota increase for ECS tasks"
    },
    "request_id": "req-550e8400-e29b-41d4",
    "timestamp": "2026-07-23T10:30:00Z",
    "documentation_url": "https://docs.platform.com/errors/DEPLOYMENT_FAILED"
  }
}
```

### 7.2 Error Categories & HTTP Status Codes

| Category | HTTP Code | Error Codes | Retry? |
|----------|-----------|-------------|--------|
| Validation | 400 | `INVALID_REQUEST`, `MISSING_FIELD`, `INVALID_FORMAT` | No |
| Authentication | 401 | `TOKEN_EXPIRED`, `INVALID_TOKEN`, `UNAUTHORIZED` | After refresh |
| Authorization | 403 | `FORBIDDEN`, `INSUFFICIENT_PERMISSIONS`, `QUOTA_EXCEEDED` | No |
| Not Found | 404 | `PROJECT_NOT_FOUND`, `RESOURCE_NOT_FOUND` | No |
| Conflict | 409 | `STATE_CONFLICT`, `DUPLICATE_RESOURCE`, `CONCURRENT_MODIFICATION` | After resolve |
| Rate Limited | 429 | `RATE_LIMIT_EXCEEDED` | After backoff |
| External Service | 502 | `AWS_SERVICE_ERROR`, `GIT_CLONE_FAILED`, `AI_SERVICE_ERROR` | With backoff |
| Timeout | 504 | `ANALYSIS_TIMEOUT`, `DEPLOYMENT_TIMEOUT` | With longer timeout |
| Internal | 500 | `INTERNAL_ERROR`, `UNEXPECTED_ERROR` | With backoff |

### 7.3 Exception Hierarchy

```java
// Base exception
public abstract class PlatformException extends RuntimeException {
    private final String errorCode;
    private final Map<String, Object> details;
    private final boolean retryable;
    
    public abstract HttpStatus getHttpStatus();
}

// Specific exceptions
public class ResourceNotFoundException extends PlatformException { /* 404 */ }
public class StateTransitionException extends PlatformException { /* 409 */ }
public class AnalysisException extends PlatformException { /* 500/502 */ }
public class DeploymentException extends PlatformException { /* 500/502 */ }
public class AWSCredentialException extends PlatformException { /* 400/403 */ }
public class AIServiceException extends PlatformException { /* 502/504 */ }
public class QuotaExceededException extends PlatformException { /* 429 */ }
```

### 7.4 Global Exception Handler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(404).body(buildError(ex));
    }

    @ExceptionHandler(StateTransitionException.class)
    public ResponseEntity<ErrorResponse> handleConflict(StateTransitionException ex) {
        return ResponseEntity.status(409).body(buildError(ex));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ConstraintViolationException ex) {
        ErrorResponse error = ErrorResponse.builder()
            .code("VALIDATION_ERROR")
            .message("Request validation failed")
            .details(extractViolations(ex))
            .build();
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(500).body(
            ErrorResponse.builder()
                .code("INTERNAL_ERROR")
                .message("An unexpected error occurred")
                .requestId(MDC.get("requestId"))
                .build()
        );
    }
}
```

### 7.5 Retry Strategy

```yaml
# Retry configuration per operation type
retry:
  analysis:
    max_attempts: 3
    backoff: exponential
    initial_interval_ms: 1000
    max_interval_ms: 30000
    multiplier: 2.0
    retryable_exceptions:
      - GitCloneTimeoutException
      - AnalyzerUnavailableException
  
  ai_service:
    max_attempts: 3
    backoff: exponential
    initial_interval_ms: 2000
    max_interval_ms: 60000
    multiplier: 2.0
    retryable_exceptions:
      - ThrottlingException
      - ModelTimeoutException
      - ServiceUnavailableException
  
  deployment:
    max_attempts: 2
    backoff: fixed
    interval_ms: 5000
    retryable_steps:
      - TERRAFORM_INIT
      - DOCKER_PUSH
      - HEALTH_CHECK
    non_retryable_steps:
      - TERRAFORM_APPLY  # State corruption risk
```

### 7.6 Circuit Breaker Pattern

```java
@Service
public class AIServiceClient {
    
    @CircuitBreaker(name = "bedrockService", fallbackMethod = "fallbackAssessment")
    @Retry(name = "bedrockRetry")
    @TimeLimiter(name = "bedrockTimeout")
    public CompletableFuture<AssessmentResult> requestAssessment(AssessmentInput input) {
        return aiServiceWebClient.post()
            .uri("/ai/assess")
            .bodyValue(input)
            .retrieve()
            .bodyToMono(AssessmentResult.class)
            .toFuture();
    }

    private CompletableFuture<AssessmentResult> fallbackAssessment(
            AssessmentInput input, Throwable t) {
        log.warn("AI service unavailable, returning cached/partial assessment", t);
        return CompletableFuture.completedFuture(
            AssessmentResult.partial("AI service temporarily unavailable")
        );
    }
}
```

---

## 8. Event-Driven Design

### 8.1 Event Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          EVENT-DRIVEN ARCHITECTURE                            │
└─────────────────────────────────────────────────────────────────────────────┘

┌──────────────┐       ┌───────────────────────────────┐       ┌──────────────┐
│   Backend    │       │      Amazon EventBridge        │       │  AI Service  │
│   Service    │──────▶│                               │──────▶│              │
└──────────────┘       │  Event Bus: modernization-bus │       └──────────────┘
                       │                               │
┌──────────────┐       │  Rules:                       │       ┌──────────────┐
│  Analyzers   │──────▶│  - analysis.* → SQS queues   │──────▶│Deploy Engine │
└──────────────┘       │  - assessment.* → Lambda      │       └──────────────┘
                       │  - deployment.* → SNS + SQS   │
┌──────────────┐       │  - project.* → DLQ + Archive  │       ┌──────────────┐
│ Mod. Engine  │──────▶│                               │──────▶│Report Gen    │
└──────────────┘       └───────────────────────────────┘       └──────────────┘
```

### 8.2 Event Catalog

| Event Name | Source | Consumers | Payload |
|------------|--------|-----------|---------|
| `project.created` | Backend | Notification Svc | `{projectId, ownerId, name}` |
| `project.state_changed` | Backend | All services, Audit | `{projectId, from, to, timestamp}` |
| `analysis.started` | Backend | WebSocket Notifier | `{projectId, analysisId, types}` |
| `analysis.progress` | Analyzers | WebSocket Notifier | `{projectId, analysisId, percent, step}` |
| `analysis.completed` | Analyzers | Backend, AI Service | `{projectId, analysisId, results}` |
| `analysis.failed` | Analyzers | Backend, Notification | `{projectId, analysisId, error}` |
| `assessment.started` | AI Service | WebSocket Notifier | `{projectId, assessmentId}` |
| `assessment.completed` | AI Service | Backend, Report Gen | `{projectId, assessmentId, scores}` |
| `architecture.recommended` | AI Service | Backend | `{projectId, recommendation}` |
| `architecture.approved` | Backend | Mod Engine, TF Gen | `{projectId, architecture}` |
| `modernization.started` | Mod Engine | WebSocket Notifier | `{projectId, services}` |
| `modernization.completed` | Mod Engine | Backend, CI/CD Gen | `{projectId, artifacts}` |
| `infrastructure.generated` | TF Generator | Backend | `{projectId, terraformFiles}` |
| `infrastructure.validated` | TF Generator | Backend | `{projectId, planOutput}` |
| `deployment.started` | Deploy Engine | WebSocket, Notif | `{projectId, deployId, env}` |
| `deployment.step_completed` | Deploy Engine | WebSocket | `{deployId, step, result}` |
| `deployment.completed` | Deploy Engine | Backend, Report | `{deployId, url, duration}` |
| `deployment.failed` | Deploy Engine | Backend, Notif | `{deployId, step, error}` |
| `deployment.rollback_initiated` | Deploy Engine | Backend, Notif | `{deployId, reason}` |
| `report.generated` | Report Gen | Backend | `{projectId, reportId, type, url}` |
| `cost.estimated` | TF Generator | Backend | `{projectId, monthlyCost}` |

### 8.3 Event Schema (CloudEvents format)

```json
{
  "specversion": "1.0",
  "type": "com.modernize.platform.deployment.step_completed",
  "source": "/deployment-engine/orchestrator",
  "id": "evt-550e8400-e29b-41d4-a716-446655440000",
  "time": "2026-07-23T10:30:00.000Z",
  "datacontenttype": "application/json",
  "subject": "projects/proj-123/deployments/dep-456",
  "data": {
    "project_id": "proj-123",
    "deployment_id": "dep-456",
    "step": {
      "order": 4,
      "name": "Terraform Apply",
      "type": "TERRAFORM_APPLY",
      "status": "COMPLETED",
      "duration_ms": 45000,
      "resources_created": 12,
      "resources_modified": 0,
      "resources_destroyed": 0
    },
    "overall_progress_percent": 55
  }
}
```

### 8.4 Event Consumers Configuration

```java
// SQS Consumer for analysis events
@Component
public class AnalysisEventConsumer {
    
    @SqsListener("${sqs.queue.analysis-events}")
    public void handleAnalysisEvent(
            @Payload AnalysisEvent event,
            @Header("ce-type") String eventType) {
        
        switch (eventType) {
            case "analysis.completed" -> handleAnalysisCompleted(event);
            case "analysis.failed" -> handleAnalysisFailed(event);
            case "analysis.progress" -> handleAnalysisProgress(event);
        }
    }
    
    private void handleAnalysisCompleted(AnalysisEvent event) {
        // 1. Update project state
        projectService.transitionState(event.getProjectId(), ANALYZED);
        
        // 2. Auto-trigger assessment if configured
        if (projectConfig.isAutoAssessEnabled()) {
            assessmentService.startAssessment(event.getProjectId());
        }
        
        // 3. Notify via WebSocket
        webSocketService.sendToProject(event.getProjectId(), 
            new StatusUpdate("ANALYSIS_COMPLETE", event.getSummary()));
    }
}
```

### 8.5 Dead Letter Queue (DLQ) Strategy

```yaml
# DLQ configuration
dlq:
  max_receive_count: 3          # Move to DLQ after 3 failed processing attempts
  retention_days: 14            # Keep failed events for 14 days
  alarm_threshold: 10           # Alert if DLQ depth > 10
  
  reprocessing:
    enabled: true
    schedule: "rate(1 hour)"    # Retry DLQ messages every hour
    max_reprocess_age_hours: 72 # Don't retry messages older than 72h
```

---

## 9. Configuration Management

### 9.1 Application Configuration (Spring Boot)

```yaml
# application.yml - Base configuration
spring:
  application:
    name: modernization-platform
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:modernize}
    username: ${DB_USERNAME:postgres}
    password: ${DB_PASSWORD:}
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      idle-timeout: 300000
      connection-timeout: 20000

  jpa:
    hibernate:
      ddl-auto: validate
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        default_schema: public
        jdbc:
          batch_size: 50
        order_inserts: true
        order_updates: true

  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true

  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD:}
    lettuce:
      pool:
        max-active: 16
        max-idle: 8

server:
  port: ${SERVER_PORT:8080}
  servlet:
    context-path: /api

# Custom platform configuration
platform:
  jwt:
    secret: ${JWT_SECRET}
    access-token-expiry: 3600        # 1 hour
    refresh-token-expiry: 604800     # 7 days
    issuer: modernization-platform

  aws:
    region: ${AWS_REGION:us-east-1}
    s3:
      artifacts-bucket: ${S3_ARTIFACTS_BUCKET:modernize-artifacts}
      reports-bucket: ${S3_REPORTS_BUCKET:modernize-reports}
    sqs:
      analysis-queue: ${SQS_ANALYSIS_QUEUE}
      deployment-queue: ${SQS_DEPLOYMENT_QUEUE}
      event-bus-name: ${EVENTBRIDGE_BUS:modernization-bus}
    secrets-manager:
      prefix: /modernize/credentials/

  services:
    ai-service:
      url: ${AI_SERVICE_URL:http://localhost:8001}
      timeout-seconds: 120
    deployment-engine:
      url: ${DEPLOYMENT_ENGINE_URL:http://localhost:8002}
      timeout-seconds: 300
    terraform-generator:
      url: ${TF_GENERATOR_URL:http://localhost:8003}
      timeout-seconds: 60
    analyzers:
      java:
        url: ${JAVA_ANALYZER_URL:http://localhost:9001}
      dotnet:
        url: ${DOTNET_ANALYZER_URL:http://localhost:9002}
      nodejs:
        url: ${NODEJS_ANALYZER_URL:http://localhost:9003}

  analysis:
    max-repo-size-mb: 500
    clone-timeout-seconds: 300
    max-concurrent-analyses: 10

  deployment:
    max-concurrent-deployments: 5
    default-health-check-retries: 5
    terraform-state-bucket: ${TF_STATE_BUCKET}
    terraform-lock-table: ${TF_LOCK_TABLE}

  websocket:
    allowed-origins: ${WS_ALLOWED_ORIGINS:http://localhost:3000}
    heartbeat-interval-ms: 25000
```

### 9.2 Environment-Specific Overrides

```yaml
# application-dev.yml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/modernize_dev

platform:
  jwt:
    access-token-expiry: 86400      # 24h for dev convenience
  analysis:
    max-concurrent-analyses: 3       # Limited for dev
  deployment:
    max-concurrent-deployments: 2

logging:
  level:
    com.modernize: DEBUG
    org.springframework.web: DEBUG

---
# application-prod.yml
spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST}:5432/${DB_NAME}
    hikari:
      maximum-pool-size: 50

platform:
  jwt:
    access-token-expiry: 1800        # 30 min for prod security
  analysis:
    max-concurrent-analyses: 20
  deployment:
    max-concurrent-deployments: 10

logging:
  level:
    com.modernize: INFO
    org.springframework: WARN

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
```

### 9.3 AI Service Configuration

```python
# ai-service/app/core/config.py
from pydantic_settings import BaseSettings

class Settings(BaseSettings):
    # Service
    service_name: str = "ai-service"
    environment: str = "dev"
    debug: bool = False
    port: int = 8001
    
    # AWS Bedrock
    aws_region: str = "us-east-1"
    bedrock_model_id: str = "anthropic.claude-3-sonnet-20240229-v1:0"
    bedrock_max_tokens: int = 4096
    bedrock_temperature: float = 0.3
    bedrock_timeout_seconds: int = 120
    
    # Rate limiting
    max_concurrent_requests: int = 10
    max_tokens_per_minute: int = 100000
    
    # Prompt configuration
    prompt_template_dir: str = "./prompts/templates"
    max_context_tokens: int = 150000
    
    # Backend callback
    backend_url: str = "http://localhost:8080/api"
    backend_api_key: str = ""
    
    # Redis (for caching)
    redis_url: str = "redis://localhost:6379"
    cache_ttl_seconds: int = 3600
    
    # Observability
    otlp_endpoint: str = "http://localhost:4317"
    
    class Config:
        env_file = ".env"
        env_prefix = "AI_"
```

### 9.4 Deployment Engine Configuration

```python
# deployment-engine/app/core/config.py
class DeploymentConfig(BaseSettings):
    # Service
    service_name: str = "deployment-engine"
    port: int = 8002
    
    # AWS
    aws_region: str = "us-east-1"
    
    # Terraform
    terraform_version: str = "1.7.0"
    terraform_state_bucket: str = ""
    terraform_state_key_prefix: str = "deployments/"
    terraform_lock_table: str = "terraform-locks"
    terraform_plan_timeout: int = 300
    terraform_apply_timeout: int = 900
    
    # Docker
    docker_build_timeout: int = 600
    ecr_repository_prefix: str = "modernize"
    
    # ECS
    ecs_deploy_timeout: int = 600
    ecs_health_check_interval: int = 30
    ecs_healthy_threshold: int = 3
    
    # Rollback
    auto_rollback_enabled: bool = True
    max_rollback_attempts: int = 2
    
    # Notifications
    event_bus_name: str = "modernization-bus"
    sns_notification_topic: str = ""
    
    # Concurrency
    max_concurrent_deployments: int = 5
    step_execution_pool_size: int = 10
    
    class Config:
        env_file = ".env"
        env_prefix = "DEPLOY_"
```

### 9.5 Infrastructure as Code Configuration

```hcl
# infrastructure/terraform/environments/prod/variables.tf

variable "environment" {
  description = "Environment name"
  type        = string
  default     = "prod"
}

variable "vpc_cidr" {
  description = "VPC CIDR block"
  type        = string
  default     = "10.0.0.0/16"
}

variable "availability_zones" {
  description = "Number of AZs"
  type        = number
  default     = 3
}

variable "ecs_services" {
  description = "ECS service configurations"
  type = map(object({
    cpu           = number
    memory        = number
    desired_count = number
    min_count     = number
    max_count     = number
    port          = number
  }))
  default = {
    backend = {
      cpu           = 1024
      memory        = 2048
      desired_count = 3
      min_count     = 2
      max_count     = 10
      port          = 8080
    }
    ai-service = {
      cpu           = 2048
      memory        = 4096
      desired_count = 2
      min_count     = 1
      max_count     = 8
      port          = 8001
    }
    deployment-engine = {
      cpu           = 1024
      memory        = 2048
      desired_count = 2
      min_count     = 1
      max_count     = 5
      port          = 8002
    }
  }
}

variable "rds_config" {
  description = "RDS configuration"
  type = object({
    engine_version    = string
    instance_class    = string
    allocated_storage = number
    multi_az          = bool
  })
  default = {
    engine_version    = "15.4"
    instance_class    = "db.r6g.xlarge"
    allocated_storage = 100
    multi_az          = true
  }
}

variable "elasticache_config" {
  description = "ElastiCache Redis configuration"
  type = object({
    node_type       = string
    num_cache_nodes = number
    engine_version  = string
  })
  default = {
    node_type       = "cache.r6g.large"
    num_cache_nodes = 3
    engine_version  = "7.0"
  }
}
```

### 9.6 Docker Compose (Local Development)

```yaml
# docker-compose.yml
version: '3.9'

services:
  # ─── Database ───────────────────────────────────
  postgres:
    image: postgres:15-alpine
    environment:
      POSTGRES_DB: modernize_dev
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U postgres"]
      interval: 5s
      timeout: 5s
      retries: 5

  # ─── Cache ──────────────────────────────────────
  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s
      timeout: 3s

  # ─── Message Broker (LocalStack) ───────────────
  localstack:
    image: localstack/localstack:latest
    ports:
      - "4566:4566"
    environment:
      SERVICES: sqs,s3,secretsmanager,events
      DEFAULT_REGION: us-east-1
    volumes:
      - "./infrastructure/scripts/localstack-init.sh:/etc/localstack/init/ready.d/init.sh"

  # ─── Backend API ────────────────────────────────
  backend:
    build:
      context: ./backend
      dockerfile: Dockerfile
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: dev
      DB_HOST: postgres
      DB_PORT: 5432
      DB_NAME: modernize_dev
      DB_USERNAME: postgres
      DB_PASSWORD: postgres
      REDIS_HOST: redis
      AI_SERVICE_URL: http://ai-service:8001
      DEPLOYMENT_ENGINE_URL: http://deployment-engine:8002
      AWS_ENDPOINT_URL: http://localstack:4566
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy
      localstack:
        condition: service_started

  # ─── AI Service ─────────────────────────────────
  ai-service:
    build:
      context: ./ai-service
      dockerfile: Dockerfile
    ports:
      - "8001:8001"
    environment:
      AI_ENVIRONMENT: dev
      AI_AWS_REGION: us-east-1
      AI_REDIS_URL: redis://redis:6379
      AI_BACKEND_URL: http://backend:8080/api
    depends_on:
      - redis

  # ─── Deployment Engine ──────────────────────────
  deployment-engine:
    build:
      context: ./deployment-engine
      dockerfile: Dockerfile
    ports:
      - "8002:8002"
    environment:
      DEPLOY_AWS_REGION: us-east-1
      DEPLOY_EVENT_BUS_NAME: modernization-bus
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock  # For Docker builds
    depends_on:
      - localstack

  # ─── Frontend ───────────────────────────────────
  frontend:
    build:
      context: ./frontend
      dockerfile: Dockerfile
      target: development
    ports:
      - "3000:3000"
    environment:
      VITE_API_URL: http://localhost:8080/api/v1
      VITE_WS_URL: ws://localhost:8080/ws
    volumes:
      - ./frontend/src:/app/src  # Hot reload
    depends_on:
      - backend

volumes:
  postgres_data:
```

### 9.7 Secrets Management Strategy

```
┌─────────────────────────────────────────────────────────────────────────┐
│                     SECRETS MANAGEMENT                                    │
└─────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────┐
│        AWS Secrets Manager               │
├─────────────────────────────────────────┤
│                                         │
│  /modernize/prod/db-credentials         │  → PostgreSQL credentials
│  /modernize/prod/redis-credentials      │  → Redis auth token
│  /modernize/prod/jwt-signing-key        │  → JWT RSA private key
│  /modernize/prod/oauth-client-secret    │  → OAuth2 client secrets
│  /modernize/credentials/{user}/{name}   │  → User AWS credentials (encrypted)
│                                         │
└─────────────────────────────────────────┘

┌─────────────────────────────────────────┐
│        AWS Systems Manager               │
│        Parameter Store                   │
├─────────────────────────────────────────┤
│                                         │
│  /modernize/prod/config/db-host         │  → Database hostname
│  /modernize/prod/config/redis-host      │  → Redis hostname
│  /modernize/prod/config/ai-model-id     │  → Bedrock model identifier
│  /modernize/prod/config/feature-flags   │  → Feature toggles (JSON)
│                                         │
└─────────────────────────────────────────┘

Rotation Policy:
- Database credentials: 90-day automatic rotation
- JWT signing keys: 30-day rotation with overlap period
- User AWS credentials: No rotation (cross-account role assumption)
- API keys: 180-day rotation with notification
```

### 9.8 Feature Flags

```json
// Stored in Parameter Store: /modernize/prod/config/feature-flags
{
  "auto_assessment_on_analysis_complete": true,
  "enable_cost_estimation": true,
  "enable_landing_zone": true,
  "max_file_size_for_ai_analysis_kb": 100,
  "enable_canary_deployments": false,
  "enable_multi_region_deployment": false,
  "ai_model_override": null,
  "maintenance_mode": false,
  "allowed_deployment_regions": ["us-east-1", "us-west-2", "eu-west-1"],
  "beta_features": {
    "serverless_modernization": false,
    "auto_test_generation": true,
    "real_time_cost_tracking": false
  }
}
```

### 9.9 Observability Configuration

```yaml
# Distributed tracing, metrics, and logging configuration

observability:
  tracing:
    enabled: true
    exporter: otlp
    endpoint: ${OTLP_ENDPOINT:http://localhost:4317}
    sampling_rate: 1.0               # 100% in dev, 10% in prod
    propagation: W3C                 # W3C TraceContext
    
  metrics:
    enabled: true
    exporter: prometheus
    endpoint: /actuator/prometheus
    custom_metrics:
      - name: analysis_duration_seconds
        type: histogram
        description: "Time to complete code analysis"
        buckets: [5, 10, 30, 60, 120, 300]
      - name: deployment_step_duration_seconds
        type: histogram
        description: "Duration of each deployment step"
      - name: ai_token_usage_total
        type: counter
        description: "Total AI tokens consumed"
        labels: [model, operation]
      - name: active_deployments
        type: gauge
        description: "Currently active deployments"
    
  logging:
    format: json
    level: INFO
    fields:
      - timestamp
      - level
      - message
      - service
      - trace_id
      - span_id
      - request_id
      - project_id
      - user_id
    
  alerting:
    rules:
      - name: high_error_rate
        condition: "rate(http_server_errors_total[5m]) > 0.05"
        severity: critical
        notification: [pagerduty, slack]
      - name: deployment_failure
        condition: "deployment_status == 'FAILED'"
        severity: high
        notification: [slack, email]
      - name: ai_service_latency
        condition: "ai_request_duration_p99 > 60s"
        severity: warning
        notification: [slack]
```

---

## Appendix A: Technology Stack Summary

| Layer | Technology | Version |
|-------|-----------|---------|
| Frontend | React + TypeScript | 18.x + 5.x |
| Frontend Build | Vite | 5.x |
| Frontend State | Redux Toolkit | 2.x |
| Frontend UI | Tailwind CSS + shadcn/ui | 3.x |
| Backend API | Spring Boot | 3.3.x |
| Backend Language | Java | 21 (LTS) |
| Database | PostgreSQL | 15.x |
| Cache | Redis | 7.x |
| AI Orchestration | Python + FastAPI | 3.12 + 0.110 |
| AI Model | AWS Bedrock (Claude 3) | Sonnet/Haiku |
| IaC | Terraform | 1.7.x |
| Container Registry | Amazon ECR | - |
| Compute | ECS Fargate | - |
| Message Bus | Amazon EventBridge + SQS | - |
| Object Storage | Amazon S3 | - |
| Authentication | Amazon Cognito + JWT | - |
| Secrets | AWS Secrets Manager | - |
| CI/CD | GitHub Actions + CodePipeline | - |
| Monitoring | CloudWatch + X-Ray + Prometheus | - |
| API Documentation | OpenAPI 3.0 (Springdoc) | - |

---

## Appendix B: Non-Functional Requirements

| Requirement | Target | Measurement |
|-------------|--------|-------------|
| API Response Time (p95) | < 500ms | CloudWatch metrics |
| Analysis Completion | < 5 min (avg repo) | Custom metrics |
| AI Assessment Time | < 2 min | Custom metrics |
| Deployment Time | < 15 min | Step duration sum |
| System Availability | 99.9% | Uptime monitoring |
| Concurrent Users | 500 | Load testing |
| Data Retention | 2 years (projects) | DB policy |
| RPO (Recovery Point) | 1 hour | Backup frequency |
| RTO (Recovery Time) | 4 hours | DR runbook |
| Max Repository Size | 500 MB | Validation |
| Max Concurrent Deployments | 10 per org | Rate limiting |

---

*End of Low-Level Design Document*
