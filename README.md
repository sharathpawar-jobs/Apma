# AI-Powered Application Modernization Platform

An AI-powered application modernization assessment and AWS Infrastructure-as-Code generation platform.
It analyzes existing application source code, recommends modernization strategies, generates AWS target
architectures, and produces a validated, deployment-ready Terraform package for customers to review and
deploy in their own AWS environments. APMA does not deploy resources into a customer's AWS account and
does not require AWS deployment credentials - the customer's implementation team executes the generated
Terraform themselves, under their own change-management process.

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
- **Deployment-Ready Package Generation** — Generate, statically validate, and security-review production-oriented Terraform for the target architecture, packaged with a README and deployment instructions for the customer to run themselves
- **Containerization** — Generate Dockerfiles and ECS task definitions
- **Cost Estimation** — Compare current vs. cloud-native operational costs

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
├── infrastructure/             # Platform's own AWS environment (reference IaC)
├── terraform-modules/          # Reusable modules referenced by the Terraform packages APMA generates - the customer's own team applies these, APMA never does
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

## API Documentation

With the backend running, access Swagger UI at: http://localhost:8080/swagger-ui.html

## License

Proprietary — Internal Use Only
