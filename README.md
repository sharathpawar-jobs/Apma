# AI-Powered Application Modernization Platform

An intelligent platform that automates the assessment, planning, and execution of legacy application modernization to AWS cloud-native architectures.

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        Frontend (React 18)                       │
│              TypeScript + Vite + Tailwind CSS                    │
└─────────────────────────┬───────────────────────────────────────┘
                          │ REST API
┌─────────────────────────▼───────────────────────────────────────┐
│                   Backend (Spring Boot 3.2)                      │
│           Java 21 + PostgreSQL + Redis + AWS SDK                 │
└──────┬──────────┬──────────┬──────────┬─────────────────────────┘
       │          │          │          │
┌──────▼───┐ ┌───▼────┐ ┌───▼────┐ ┌───▼──────┐
│  Bedrock │ │  SQS   │ │   S3   │ │ Cognito  │
│  (AI)    │ │(Queue) │ │(Store) │ │ (Auth)   │
└──────────┘ └────────┘ └────────┘ └──────────┘
```

## Features

- **Repository Analysis** — Clone and analyze legacy codebases (Java, .NET, COBOL, PHP)
- **AI Assessment** — Amazon Bedrock-powered modernization recommendations
- **Infrastructure Generation** — Auto-generate Terraform for target architecture
- **Containerization** — Generate Dockerfiles and ECS task definitions
- **CI/CD Pipeline** — Auto-create CodePipeline/CodeBuild configurations
- **Cost Estimation** — Compare current vs. cloud-native operational costs
- **Deployment Orchestration** — Manage phased deployments to AWS

## Quick Start

### Prerequisites

- Java 21 (Amazon Corretto recommended)
- Node.js 20+ and npm
- Docker & Docker Compose
- AWS CLI v2 configured

### 1. Start Local Infrastructure

```bash
docker-compose up -d
```

This starts PostgreSQL 16, Redis, and LocalStack (S3, SQS, SNS).

### 2. Start Backend

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Backend runs on http://localhost:8080

### 3. Start Frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend runs on http://localhost:5173

### 4. Access the Platform

Open http://localhost:5173 in your browser.

- Default dev credentials: `admin@modernize.dev` / `password123`

## Project Structure

```
modernization-platform/
├── backend/                    # Spring Boot 3.2 API
├── frontend/                   # React 18 + TypeScript + Vite
├── infrastructure/             # Platform's own AWS deployment
├── terraform-modules/          # Reusable modules for customer deployments
├── docs/                       # Design documents
├── docker-compose.yml          # Local development environment
└── README.md
```

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Frontend | React 18, TypeScript, Vite, Tailwind CSS, TanStack Query |
| Backend | Spring Boot 3.2, Java 21, Spring Security, Spring Data JPA |
| Database | PostgreSQL 16, Flyway migrations |
| Cache | Redis 7 |
| AI/ML | Amazon Bedrock (Claude 3 Sonnet) |
| Auth | Amazon Cognito + JWT |
| Storage | Amazon S3 |
| Queue | Amazon SQS |
| IaC | Terraform 1.6+ |
| Container | Docker, Amazon ECS Fargate |
| CI/CD | AWS CodePipeline, CodeBuild |

## API Documentation

With the backend running, access Swagger UI at: http://localhost:8080/swagger-ui.html

## License

Proprietary — Internal Use Only
