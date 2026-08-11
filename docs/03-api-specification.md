# REST API Specification

## AI-Powered Application Modernization Platform

**Version:** 1.0.0  
**Base URL:** `https://api.modernization-platform.io/api`  
**Protocol:** HTTPS  
**Content-Type:** `application/json`

---

## Table of Contents

1. [Overview](#1-overview)
2. [Authentication](#2-authentication-apiauth)
3. [Projects](#3-projects-apiprojects)
4. [Repository Analysis](#4-repository-analysis-apianalysis)
5. [AI Assessment](#5-ai-assessment-apiai)
6. [AWS Credentials](#6-aws-credentials-apiaws)
7. [Landing Zone](#7-landing-zone-apilanding-zone)
8. [Infrastructure](#8-infrastructure-apiinfrastructure)
9. [Containerization](#9-containerization-apicontainers)
10. [Deployment](#10-deployment-apideployment)
11. [CI/CD](#11-cicd-apicicd)
12. [Reports](#12-reports-apireports)
13. [Cost Estimation](#13-cost-estimation-apicost)
14. [Logs](#14-logs-apilogs)
15. [Common Error Responses](#15-common-error-responses)
16. [Rate Limiting](#16-rate-limiting)
17. [Pagination](#17-pagination)

---

## 1. Overview

### Base URL

All API endpoints are relative to:

```
https://api.modernization-platform.io/api
```

### Authentication

All endpoints (except `/auth/register` and `/auth/login`) require a valid JWT Bearer token in the `Authorization` header:

```
Authorization: Bearer <access_token>
```

### Request/Response Format

- All request bodies must be JSON (`Content-Type: application/json`)
- All responses return JSON
- Dates are in ISO 8601 format (`2026-07-23T10:30:00Z`)
- IDs are UUIDs unless otherwise noted

### Standard Response Envelope

```json
{
  "success": true,
  "data": { },
  "message": "Operation completed successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### Standard Error Envelope

```json
{
  "success": false,
  "error": {
    "code": "RESOURCE_NOT_FOUND",
    "message": "Project with ID 'abc-123' not found",
    "details": []
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

---

## 2. Authentication (`/api/auth`)

### 2.1 Register User

Creates a new user account.

**Endpoint:** `POST /api/auth/register`  
**Auth Required:** No

#### Request Body

```json
{
  "email": "developer@company.com",
  "password": "SecureP@ss123!",
  "firstName": "Jane",
  "lastName": "Smith",
  "organization": "Acme Corp",
  "role": "platform_engineer"
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `email` | string | Yes | Valid email address |
| `password` | string | Yes | Min 8 chars, must include uppercase, lowercase, number, special char |
| `firstName` | string | Yes | User's first name |
| `lastName` | string | Yes | User's last name |
| `organization` | string | No | Organization name |
| `role` | string | No | One of: `admin`, `platform_engineer`, `developer`, `viewer` |

#### Response — `201 Created`

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "usr-550e8400-e29b-41d4-a716-446655440000",
      "email": "developer@company.com",
      "firstName": "Jane",
      "lastName": "Smith",
      "organization": "Acme Corp",
      "role": "platform_engineer",
      "createdAt": "2026-07-23T10:30:00Z"
    },
    "tokens": {
      "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "expiresIn": 3600,
      "tokenType": "Bearer"
    }
  },
  "message": "User registered successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Invalid input (weak password, invalid email) |
| `409` | `USER_EXISTS` | Email already registered |
| `429` | `RATE_LIMIT_EXCEEDED` | Too many registration attempts |

---

### 2.2 Login

Authenticates a user and returns access/refresh tokens.

**Endpoint:** `POST /api/auth/login`  
**Auth Required:** No

#### Request Body

```json
{
  "email": "developer@company.com",
  "password": "SecureP@ss123!"
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `email` | string | Yes | Registered email address |
| `password` | string | Yes | Account password |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "user": {
      "id": "usr-550e8400-e29b-41d4-a716-446655440000",
      "email": "developer@company.com",
      "firstName": "Jane",
      "lastName": "Smith",
      "organization": "Acme Corp",
      "role": "platform_engineer",
      "lastLoginAt": "2026-07-23T10:30:00Z"
    },
    "tokens": {
      "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "expiresIn": 3600,
      "tokenType": "Bearer"
    }
  },
  "message": "Login successful",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Missing required fields |
| `401` | `INVALID_CREDENTIALS` | Email or password incorrect |
| `403` | `ACCOUNT_LOCKED` | Account locked due to too many failed attempts |
| `429` | `RATE_LIMIT_EXCEEDED` | Too many login attempts |

---

### 2.3 Refresh Token

Exchanges a valid refresh token for a new access token.

**Endpoint:** `POST /api/auth/refresh-token`  
**Auth Required:** No (uses refresh token in body)

#### Request Body

```json
{
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `refreshToken` | string | Yes | Valid refresh token from login/register |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "tokens": {
      "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
      "expiresIn": 3600,
      "tokenType": "Bearer"
    }
  },
  "message": "Token refreshed successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Missing refresh token |
| `401` | `TOKEN_EXPIRED` | Refresh token has expired |
| `401` | `TOKEN_INVALID` | Refresh token is invalid or revoked |

---

### 2.4 Get User Profile

Returns the authenticated user's profile information.

**Endpoint:** `GET /api/auth/profile`  
**Auth Required:** Yes

#### Request Headers

```
Authorization: Bearer <access_token>
```

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "id": "usr-550e8400-e29b-41d4-a716-446655440000",
    "email": "developer@company.com",
    "firstName": "Jane",
    "lastName": "Smith",
    "organization": "Acme Corp",
    "role": "platform_engineer",
    "permissions": [
      "projects:read",
      "projects:write",
      "projects:delete",
      "infrastructure:deploy",
      "reports:read"
    ],
    "preferences": {
      "defaultRegion": "us-east-1",
      "notifications": true,
      "theme": "dark"
    },
    "createdAt": "2026-01-15T08:00:00Z",
    "lastLoginAt": "2026-07-23T10:30:00Z"
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `TOKEN_EXPIRED` | Access token expired |
| `401` | `TOKEN_INVALID` | Access token invalid |

---

## 3. Projects (`/api/projects`)

### 3.1 List Projects

Returns all modernization projects accessible to the authenticated user.

**Endpoint:** `GET /api/projects`  
**Auth Required:** Yes

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `page` | integer | 1 | Page number |
| `limit` | integer | 20 | Items per page (max 100) |
| `status` | string | — | Filter by status: `created`, `analyzing`, `assessed`, `deploying`, `completed`, `failed` |
| `search` | string | — | Search by project name or description |
| `sortBy` | string | `createdAt` | Sort field: `name`, `createdAt`, `updatedAt`, `status` |
| `sortOrder` | string | `desc` | Sort direction: `asc`, `desc` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projects": [
      {
        "id": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
        "name": "Legacy ERP Migration",
        "description": "Modernize monolithic ERP system to microservices on AWS",
        "repositoryUrl": "https://github.com/acme/legacy-erp.git",
        "status": "assessed",
        "sourceLanguage": "Java",
        "sourceFramework": "Spring Boot 2.x",
        "targetArchitecture": "microservices",
        "targetPlatform": "AWS ECS",
        "progress": 45,
        "owner": {
          "id": "usr-550e8400-e29b-41d4-a716-446655440000",
          "name": "Jane Smith"
        },
        "createdAt": "2026-07-01T09:00:00Z",
        "updatedAt": "2026-07-23T08:15:00Z"
      }
    ],
    "pagination": {
      "page": 1,
      "limit": 20,
      "totalItems": 47,
      "totalPages": 3,
      "hasNext": true,
      "hasPrevious": false
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `400` | `VALIDATION_ERROR` | Invalid query parameters |

---

### 3.2 Create Project

Creates a new modernization project.

**Endpoint:** `POST /api/projects`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Request Body

```json
{
  "name": "Legacy ERP Migration",
  "description": "Modernize monolithic ERP system to microservices on AWS",
  "repositoryUrl": "https://github.com/acme/legacy-erp.git",
  "branch": "main",
  "sourceLanguage": "Java",
  "sourceFramework": "Spring Boot 2.x",
  "targetArchitecture": "microservices",
  "targetPlatform": "AWS ECS",
  "settings": {
    "autoAnalyze": true,
    "includeTests": true,
    "analysisDepth": "deep",
    "excludePaths": ["node_modules", "target", ".git"]
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `name` | string | Yes | Project name (3-100 chars) |
| `description` | string | No | Project description |
| `repositoryUrl` | string | Yes | Git repository URL (HTTPS or SSH) |
| `branch` | string | No | Branch to analyze (default: `main`) |
| `sourceLanguage` | string | Yes | Primary language: `Java`, `Python`, `.NET`, `Node.js`, `PHP`, `Ruby`, `Go` |
| `sourceFramework` | string | No | Framework identifier |
| `targetArchitecture` | string | Yes | Target: `microservices`, `serverless`, `hybrid` |
| `targetPlatform` | string | Yes | Platform: `AWS ECS`, `AWS EKS`, `AWS Lambda`, `AWS App Runner` |
| `settings` | object | No | Analysis settings |

#### Response — `201 Created`

```json
{
  "success": true,
  "data": {
    "id": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "name": "Legacy ERP Migration",
    "description": "Modernize monolithic ERP system to microservices on AWS",
    "repositoryUrl": "https://github.com/acme/legacy-erp.git",
    "branch": "main",
    "sourceLanguage": "Java",
    "sourceFramework": "Spring Boot 2.x",
    "targetArchitecture": "microservices",
    "targetPlatform": "AWS ECS",
    "status": "created",
    "progress": 0,
    "settings": {
      "autoAnalyze": true,
      "includeTests": true,
      "analysisDepth": "deep",
      "excludePaths": ["node_modules", "target", ".git"]
    },
    "owner": {
      "id": "usr-550e8400-e29b-41d4-a716-446655440000",
      "name": "Jane Smith"
    },
    "createdAt": "2026-07-23T10:30:00Z",
    "updatedAt": "2026-07-23T10:30:00Z"
  },
  "message": "Project created successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Invalid input data |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `409` | `DUPLICATE_PROJECT` | Project with same name and repository already exists |
| `422` | `REPOSITORY_UNREACHABLE` | Cannot access the provided repository URL |

---

### 3.3 Get Project

Returns detailed information about a specific project.

**Endpoint:** `GET /api/projects/{id}`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `id` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "id": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "name": "Legacy ERP Migration",
    "description": "Modernize monolithic ERP system to microservices on AWS",
    "repositoryUrl": "https://github.com/acme/legacy-erp.git",
    "branch": "main",
    "sourceLanguage": "Java",
    "sourceFramework": "Spring Boot 2.x",
    "targetArchitecture": "microservices",
    "targetPlatform": "AWS ECS",
    "status": "assessed",
    "progress": 45,
    "settings": {
      "autoAnalyze": true,
      "includeTests": true,
      "analysisDepth": "deep",
      "excludePaths": ["node_modules", "target", ".git"]
    },
    "metrics": {
      "totalFiles": 1247,
      "totalLines": 189432,
      "analyzedFiles": 1247,
      "issuesFound": 23,
      "readinessScore": 72
    },
    "owner": {
      "id": "usr-550e8400-e29b-41d4-a716-446655440000",
      "name": "Jane Smith"
    },
    "team": [
      {
        "id": "usr-660e8400-e29b-41d4-a716-446655440001",
        "name": "John Doe",
        "role": "developer"
      }
    ],
    "createdAt": "2026-07-01T09:00:00Z",
    "updatedAt": "2026-07-23T08:15:00Z"
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | No access to this project |
| `404` | `NOT_FOUND` | Project not found |

---

### 3.4 Delete Project

Deletes a modernization project and all associated resources.

**Endpoint:** `DELETE /api/projects/{id}`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer` (owner only)

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `id` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `destroyInfrastructure` | boolean | false | Also destroy deployed infrastructure |
| `force` | boolean | false | Force delete even if deployment is active |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "id": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "deleted": true,
    "infrastructureDestroyed": false,
    "cleanupTasks": [
      {
        "task": "remove_ecr_images",
        "status": "queued"
      },
      {
        "task": "delete_analysis_data",
        "status": "completed"
      }
    ]
  },
  "message": "Project deleted successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Only project owner or admin can delete |
| `404` | `NOT_FOUND` | Project not found |
| `409` | `ACTIVE_DEPLOYMENT` | Active deployment exists; use `force=true` to override |

---

### 3.5 Trigger Analysis

Initiates the automated code analysis pipeline for a project.

**Endpoint:** `POST /api/projects/{id}/analyze`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `id` | string | Project UUID |

#### Request Body

```json
{
  "analysisType": "full",
  "options": {
    "includeSecurityScan": true,
    "includeDependencyAudit": true,
    "includeCodeQuality": true,
    "includeApiDiscovery": true,
    "includeDatabaseAnalysis": true,
    "maxDepth": 10
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `analysisType` | string | No | `full`, `incremental`, `security_only` (default: `full`) |
| `options` | object | No | Analysis options |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "analysisId": "anl-8a3b5c7d-9e1f-4a2b-b3c4-d5e6f7a8b9c0",
    "status": "queued",
    "estimatedDuration": "5-15 minutes",
    "steps": [
      { "name": "clone_repository", "status": "pending" },
      { "name": "parse_source_code", "status": "pending" },
      { "name": "analyze_dependencies", "status": "pending" },
      { "name": "discover_apis", "status": "pending" },
      { "name": "analyze_database", "status": "pending" },
      { "name": "security_scan", "status": "pending" },
      { "name": "generate_scores", "status": "pending" }
    ]
  },
  "message": "Analysis queued successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `ANALYSIS_IN_PROGRESS` | An analysis is already running for this project |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `REPOSITORY_UNREACHABLE` | Cannot access repository |

---

### 3.6 Get Project Status

Returns the current status and progress of a project's modernization pipeline.

**Endpoint:** `GET /api/projects/{id}/status`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `id` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "overallStatus": "analyzing",
    "progress": 35,
    "currentPhase": "repository_analysis",
    "phases": [
      {
        "name": "project_setup",
        "status": "completed",
        "startedAt": "2026-07-23T09:00:00Z",
        "completedAt": "2026-07-23T09:01:00Z"
      },
      {
        "name": "repository_analysis",
        "status": "in_progress",
        "progress": 70,
        "startedAt": "2026-07-23T09:01:00Z",
        "estimatedCompletion": "2026-07-23T09:15:00Z"
      },
      {
        "name": "ai_assessment",
        "status": "pending",
        "startedAt": null,
        "completedAt": null
      },
      {
        "name": "infrastructure_generation",
        "status": "pending",
        "startedAt": null,
        "completedAt": null
      },
      {
        "name": "containerization",
        "status": "pending",
        "startedAt": null,
        "completedAt": null
      },
      {
        "name": "deployment",
        "status": "pending",
        "startedAt": null,
        "completedAt": null
      }
    ],
    "lastActivity": "Analyzing dependency graph (1,247 files processed)",
    "errors": [],
    "warnings": [
      "Deprecated dependency detected: log4j 1.x"
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

### 3.7 Get Project Timeline

Returns the full timeline of events and milestones for a project.

**Endpoint:** `GET /api/projects/{id}/timeline`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `id` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `page` | integer | 1 | Page number |
| `limit` | integer | 50 | Items per page |
| `type` | string | — | Filter: `milestone`, `action`, `error`, `warning` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "timeline": [
      {
        "id": "evt-001",
        "type": "milestone",
        "title": "Project Created",
        "description": "Modernization project initialized",
        "actor": "Jane Smith",
        "timestamp": "2026-07-01T09:00:00Z"
      },
      {
        "id": "evt-002",
        "type": "action",
        "title": "Repository Cloned",
        "description": "Successfully cloned repository (1,247 files, 189K LOC)",
        "actor": "system",
        "timestamp": "2026-07-01T09:02:30Z"
      },
      {
        "id": "evt-003",
        "type": "milestone",
        "title": "Analysis Complete",
        "description": "Full repository analysis completed. Readiness score: 72/100",
        "actor": "system",
        "timestamp": "2026-07-01T09:15:00Z"
      },
      {
        "id": "evt-004",
        "type": "warning",
        "title": "Security Vulnerability Detected",
        "description": "3 high-severity vulnerabilities found in dependencies",
        "actor": "system",
        "timestamp": "2026-07-01T09:15:00Z"
      }
    ],
    "pagination": {
      "page": 1,
      "limit": 50,
      "totalItems": 23,
      "totalPages": 1
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

## 4. Repository Analysis (`/api/analysis`)

### 4.1 Clone Repository

Triggers cloning a Git repository for analysis.

**Endpoint:** `POST /api/analysis/clone`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Request Body

```json
{
  "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
  "repositoryUrl": "https://github.com/acme/legacy-erp.git",
  "branch": "main",
  "credentials": {
    "type": "token",
    "token": "ghp_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"
  },
  "options": {
    "depth": 1,
    "submodules": true,
    "lfs": false
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `projectId` | string | Yes | Associated project UUID |
| `repositoryUrl` | string | Yes | Git repository URL |
| `branch` | string | No | Branch to clone (default: `main`) |
| `credentials` | object | No | Auth credentials for private repos |
| `credentials.type` | string | No | `token`, `ssh_key`, `basic` |
| `credentials.token` | string | No | Personal access token |
| `credentials.username` | string | No | Username for basic auth |
| `credentials.password` | string | No | Password for basic auth |
| `credentials.sshKey` | string | No | SSH private key (base64 encoded) |
| `options` | object | No | Clone options |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "cloneId": "cln-1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "cloning",
    "repositoryUrl": "https://github.com/acme/legacy-erp.git",
    "branch": "main",
    "startedAt": "2026-07-23T10:30:00Z",
    "estimatedDuration": "30-120 seconds"
  },
  "message": "Repository clone initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Invalid repository URL or options |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `PROJECT_NOT_FOUND` | Project does not exist |
| `422` | `CLONE_FAILED` | Repository unreachable or authentication failed |
| `507` | `STORAGE_LIMIT` | Storage quota exceeded |

---

### 4.2 Get Analysis Summary

Returns a high-level summary of the repository analysis.

**Endpoint:** `GET /api/analysis/{projectId}/summary`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "analyzedAt": "2026-07-23T09:15:00Z",
    "duration": "12m 34s",
    "repository": {
      "url": "https://github.com/acme/legacy-erp.git",
      "branch": "main",
      "commitHash": "a1b2c3d4e5f6789012345678901234567890abcd",
      "lastCommitDate": "2026-07-20T14:30:00Z"
    },
    "codeMetrics": {
      "totalFiles": 1247,
      "totalLines": 189432,
      "codeLines": 142598,
      "commentLines": 28416,
      "blankLines": 18418,
      "averageComplexity": 8.3,
      "maxComplexity": 47
    },
    "languages": [
      { "name": "Java", "percentage": 68.5, "files": 854, "lines": 129750 },
      { "name": "XML", "percentage": 15.2, "files": 189, "lines": 28794 },
      { "name": "SQL", "percentage": 8.1, "files": 67, "lines": 15344 },
      { "name": "JavaScript", "percentage": 5.8, "files": 98, "lines": 10987 },
      { "name": "Other", "percentage": 2.4, "files": 39, "lines": 4557 }
    ],
    "architecture": {
      "pattern": "monolithic",
      "layers": ["presentation", "business", "data_access", "persistence"],
      "entryPoints": 12,
      "modules": 8
    },
    "issues": {
      "critical": 3,
      "high": 8,
      "medium": 23,
      "low": 45
    },
    "readinessScore": 72
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or analysis not yet completed |
| `409` | `ANALYSIS_PENDING` | Analysis still in progress |

---

### 4.3 Get Dependency Graph

Returns the dependency graph for the analyzed project.

**Endpoint:** `GET /api/analysis/{projectId}/dependencies`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `type` | string | `all` | Filter: `all`, `external`, `internal`, `transitive` |
| `vulnerable` | boolean | — | Only show dependencies with known vulnerabilities |
| `outdated` | boolean | — | Only show outdated dependencies |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "totalDependencies": 156,
    "directDependencies": 42,
    "transitiveDependencies": 114,
    "vulnerabilities": {
      "critical": 1,
      "high": 2,
      "medium": 5,
      "low": 8
    },
    "outdatedCount": 18,
    "dependencies": [
      {
        "name": "org.springframework.boot:spring-boot-starter-web",
        "version": "2.7.18",
        "latestVersion": "3.3.1",
        "type": "direct",
        "scope": "compile",
        "outdated": true,
        "vulnerable": false,
        "license": "Apache-2.0",
        "usedBy": ["erp-web", "erp-api"],
        "transitiveCount": 23
      },
      {
        "name": "org.apache.logging.log4j:log4j-core",
        "version": "2.14.1",
        "latestVersion": "2.23.1",
        "type": "transitive",
        "scope": "runtime",
        "outdated": true,
        "vulnerable": true,
        "vulnerabilities": [
          {
            "id": "CVE-2021-44228",
            "severity": "critical",
            "title": "Log4Shell Remote Code Execution",
            "fixedIn": "2.17.0"
          }
        ],
        "license": "Apache-2.0",
        "usedBy": ["erp-core"]
      }
    ],
    "graph": {
      "nodes": [
        { "id": "erp-web", "type": "module", "group": "internal" },
        { "id": "erp-api", "type": "module", "group": "internal" },
        { "id": "spring-boot-starter-web", "type": "library", "group": "external" }
      ],
      "edges": [
        { "source": "erp-web", "target": "spring-boot-starter-web", "type": "depends_on" },
        { "source": "erp-api", "target": "spring-boot-starter-web", "type": "depends_on" }
      ]
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or analysis not completed |

---

### 4.4 Get Discovered APIs

Returns all APIs discovered during analysis (REST endpoints, SOAP services, message queues).

**Endpoint:** `GET /api/analysis/{projectId}/apis`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `type` | string | `all` | Filter: `all`, `rest`, `soap`, `graphql`, `grpc`, `messaging` |
| `module` | string | — | Filter by module name |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "totalApis": 87,
    "apis": [
      {
        "id": "api-001",
        "type": "rest",
        "method": "GET",
        "path": "/api/v1/orders/{orderId}",
        "description": "Retrieve order by ID",
        "module": "order-service",
        "controller": "OrderController",
        "file": "src/main/java/com/acme/erp/controller/OrderController.java",
        "line": 45,
        "authentication": "JWT",
        "parameters": [
          { "name": "orderId", "in": "path", "type": "string", "required": true }
        ],
        "responseType": "OrderDTO",
        "dependencies": ["OrderService", "OrderRepository"],
        "complexity": "low",
        "callFrequency": "high"
      },
      {
        "id": "api-002",
        "type": "rest",
        "method": "POST",
        "path": "/api/v1/orders",
        "description": "Create new order",
        "module": "order-service",
        "controller": "OrderController",
        "file": "src/main/java/com/acme/erp/controller/OrderController.java",
        "line": 78,
        "authentication": "JWT",
        "requestBody": "CreateOrderRequest",
        "responseType": "OrderDTO",
        "dependencies": ["OrderService", "InventoryService", "PaymentService"],
        "complexity": "high",
        "callFrequency": "medium"
      },
      {
        "id": "api-003",
        "type": "messaging",
        "protocol": "AMQP",
        "queue": "order.events",
        "direction": "publish",
        "messageType": "OrderCreatedEvent",
        "module": "order-service",
        "file": "src/main/java/com/acme/erp/events/OrderEventPublisher.java",
        "line": 23
      }
    ],
    "summary": {
      "rest": 72,
      "soap": 8,
      "graphql": 0,
      "grpc": 0,
      "messaging": 7
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or analysis not completed |

---

### 4.5 Get Database Analysis

Returns analysis of database schemas, queries, and data access patterns.

**Endpoint:** `GET /api/analysis/{projectId}/database`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "databases": [
      {
        "name": "erp_main",
        "type": "PostgreSQL",
        "version": "12.x",
        "tables": 67,
        "views": 12,
        "storedProcedures": 34,
        "estimatedSize": "45 GB"
      }
    ],
    "schema": {
      "tables": [
        {
          "name": "orders",
          "columns": 18,
          "rows": "~2.5M",
          "indexes": 5,
          "foreignKeys": 4,
          "referencedBy": ["order_items", "payments", "shipments"],
          "accessPattern": "read_heavy",
          "boundedContext": "order-management"
        },
        {
          "name": "customers",
          "columns": 24,
          "rows": "~500K",
          "indexes": 3,
          "foreignKeys": 1,
          "referencedBy": ["orders", "addresses", "customer_preferences"],
          "accessPattern": "read_heavy",
          "boundedContext": "customer-management"
        }
      ],
      "relationships": [
        {
          "from": "orders",
          "to": "customers",
          "type": "many_to_one",
          "column": "customer_id",
          "nullable": false
        }
      ]
    },
    "queries": {
      "total": 342,
      "complex": 28,
      "crossDomain": 15,
      "problematic": [
        {
          "file": "src/main/java/com/acme/erp/repository/ReportRepository.java",
          "line": 56,
          "type": "cross_domain_join",
          "tables": ["orders", "customers", "products", "inventory"],
          "impact": "Will require API composition in microservices",
          "suggestion": "Implement CQRS pattern with materialized view"
        }
      ]
    },
    "migrationComplexity": "medium",
    "recommendations": [
      "Split into 4 bounded context databases",
      "Implement event-driven data synchronization",
      "Replace cross-domain joins with API composition",
      "Consider CQRS for reporting queries"
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or analysis not completed |

---

### 4.6 Get Readiness Scores

Returns modernization readiness scores across multiple dimensions.

**Endpoint:** `GET /api/analysis/{projectId}/scores`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "overallScore": 72,
    "grade": "B",
    "assessedAt": "2026-07-23T09:15:00Z",
    "dimensions": [
      {
        "name": "code_quality",
        "score": 78,
        "weight": 0.2,
        "factors": [
          { "name": "Cyclomatic Complexity", "score": 65, "detail": "Average: 8.3, Max: 47" },
          { "name": "Code Duplication", "score": 82, "detail": "4.2% duplicated blocks" },
          { "name": "Test Coverage", "score": 71, "detail": "71% line coverage" },
          { "name": "Code Standards", "score": 88, "detail": "12 minor violations" }
        ]
      },
      {
        "name": "architecture_modularity",
        "score": 65,
        "weight": 0.25,
        "factors": [
          { "name": "Module Coupling", "score": 55, "detail": "High coupling between 3 modules" },
          { "name": "Cohesion", "score": 72, "detail": "Moderate cohesion in business layer" },
          { "name": "Separation of Concerns", "score": 68, "detail": "Mixed concerns in 5 classes" }
        ]
      },
      {
        "name": "dependency_health",
        "score": 58,
        "weight": 0.15,
        "factors": [
          { "name": "Outdated Dependencies", "score": 45, "detail": "18 outdated packages" },
          { "name": "Vulnerabilities", "score": 40, "detail": "1 critical, 2 high" },
          { "name": "License Compliance", "score": 95, "detail": "All licenses compatible" }
        ]
      },
      {
        "name": "cloud_readiness",
        "score": 70,
        "weight": 0.2,
        "factors": [
          { "name": "Statelessness", "score": 60, "detail": "Session state in 2 modules" },
          { "name": "Configuration", "score": 85, "detail": "Externalized via Spring profiles" },
          { "name": "12-Factor Compliance", "score": 72, "detail": "9/12 factors met" }
        ]
      },
      {
        "name": "data_complexity",
        "score": 68,
        "weight": 0.2,
        "factors": [
          { "name": "Schema Complexity", "score": 70, "detail": "67 tables, 4 domains" },
          { "name": "Cross-domain Queries", "score": 55, "detail": "15 cross-domain joins" },
          { "name": "Data Volume", "score": 80, "detail": "~45 GB manageable" }
        ]
      }
    ],
    "comparison": {
      "industryAverage": 62,
      "percentile": 78,
      "trend": "improving"
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or analysis not completed |

---

## 5. AI Assessment (`/api/ai`)

### 5.1 Trigger AI Assessment

Triggers the AI-powered assessment of the analyzed codebase.

**Endpoint:** `POST /api/ai/{projectId}/assess`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "assessmentType": "comprehensive",
  "model": "gpt-4",
  "options": {
    "includeArchitectureReview": true,
    "includeDecomposition": true,
    "includeRoadmap": true,
    "includeRiskAnalysis": true,
    "targetComplexity": "moderate",
    "teamSize": 8,
    "timeline": "6_months",
    "priorities": ["scalability", "maintainability", "cost_optimization"]
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `assessmentType` | string | No | `comprehensive`, `architecture_only`, `decomposition_only` (default: `comprehensive`) |
| `model` | string | No | AI model: `gpt-4`, `claude-3`, `custom` (default: `gpt-4`) |
| `options` | object | No | Assessment configuration |
| `options.targetComplexity` | string | No | `simple`, `moderate`, `advanced` |
| `options.teamSize` | integer | No | Team size for roadmap estimation |
| `options.timeline` | string | No | Target timeline: `3_months`, `6_months`, `12_months`, `18_months` |
| `options.priorities` | array | No | Priority list for optimization |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "assessmentId": "asm-9f8e7d6c-5b4a-3c2d-1e0f-a9b8c7d6e5f4",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "processing",
    "model": "gpt-4",
    "startedAt": "2026-07-23T10:30:00Z",
    "estimatedDuration": "3-8 minutes",
    "steps": [
      { "name": "code_comprehension", "status": "in_progress", "progress": 10 },
      { "name": "pattern_analysis", "status": "pending" },
      { "name": "architecture_assessment", "status": "pending" },
      { "name": "decomposition_analysis", "status": "pending" },
      { "name": "roadmap_generation", "status": "pending" },
      { "name": "risk_evaluation", "status": "pending" }
    ]
  },
  "message": "AI assessment initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `ANALYSIS_REQUIRED` | Repository analysis must be completed first |
| `400` | `ASSESSMENT_IN_PROGRESS` | An assessment is already running |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `503` | `AI_SERVICE_UNAVAILABLE` | AI model service temporarily unavailable |

---

### 5.2 Get Recommendations

Returns AI-generated recommendations for the modernization project.

**Endpoint:** `GET /api/ai/{projectId}/recommendations`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `category` | string | `all` | Filter: `all`, `architecture`, `security`, `performance`, `cost`, `operations` |
| `priority` | string | — | Filter: `critical`, `high`, `medium`, `low` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "assessedAt": "2026-07-23T09:30:00Z",
    "model": "gpt-4",
    "confidence": 0.87,
    "totalRecommendations": 18,
    "recommendations": [
      {
        "id": "rec-001",
        "category": "architecture",
        "priority": "critical",
        "title": "Decompose Order Processing Module",
        "description": "The order processing module has high cyclomatic complexity (47) and handles multiple bounded contexts. Decompose into Order Service, Payment Service, and Fulfillment Service.",
        "rationale": "Current monolithic implementation creates deployment bottlenecks and prevents independent scaling of high-traffic order processing.",
        "impact": {
          "effort": "high",
          "risk": "medium",
          "benefit": "high",
          "estimatedDays": 45
        },
        "implementationSteps": [
          "Define API contracts between decomposed services",
          "Implement event-driven communication via SQS/SNS",
          "Extract Order domain into standalone Spring Boot service",
          "Migrate shared database tables to service-owned schemas",
          "Implement saga pattern for distributed transactions"
        ],
        "affectedFiles": [
          "src/main/java/com/acme/erp/service/OrderService.java",
          "src/main/java/com/acme/erp/service/PaymentService.java"
        ],
        "relatedRecommendations": ["rec-003", "rec-007"]
      },
      {
        "id": "rec-002",
        "category": "security",
        "priority": "critical",
        "title": "Upgrade Log4j Dependency",
        "description": "Critical vulnerability CVE-2021-44228 (Log4Shell) detected in log4j-core 2.14.1. Upgrade to 2.23.1 immediately.",
        "rationale": "This vulnerability allows remote code execution and is actively exploited.",
        "impact": {
          "effort": "low",
          "risk": "low",
          "benefit": "critical",
          "estimatedDays": 1
        },
        "implementationSteps": [
          "Update log4j-core version in pom.xml to 2.23.1",
          "Run dependency resolution to check for conflicts",
          "Execute full test suite to verify compatibility",
          "Deploy patch to all environments"
        ],
        "affectedFiles": [
          "pom.xml",
          "erp-core/pom.xml"
        ]
      }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

### 5.3 Get Architecture Suggestion

Returns the AI-suggested target architecture for the modernized application.

**Endpoint:** `GET /api/ai/{projectId}/architecture`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "currentArchitecture": {
      "pattern": "monolithic",
      "description": "Single deployable unit with layered architecture",
      "components": [
        { "name": "ERP Application", "type": "monolith", "technology": "Spring Boot 2.x" }
      ],
      "databases": [
        { "name": "erp_main", "type": "PostgreSQL", "shared": true }
      ],
      "limitations": [
        "Single point of failure",
        "Cannot scale components independently",
        "Long deployment cycles (45 min)",
        "Tight coupling between modules"
      ]
    },
    "suggestedArchitecture": {
      "pattern": "microservices",
      "description": "Event-driven microservices on AWS ECS with service mesh",
      "confidence": 0.89,
      "services": [
        {
          "name": "order-service",
          "responsibility": "Order lifecycle management",
          "technology": "Spring Boot 3.x",
          "database": "PostgreSQL (dedicated)",
          "apis": 12,
          "events": ["OrderCreated", "OrderUpdated", "OrderCancelled"],
          "dependencies": ["inventory-service", "payment-service"],
          "scaling": { "min": 2, "max": 10, "metric": "request_count" }
        },
        {
          "name": "customer-service",
          "responsibility": "Customer data and preferences",
          "technology": "Spring Boot 3.x",
          "database": "DynamoDB",
          "apis": 8,
          "events": ["CustomerRegistered", "CustomerUpdated"],
          "dependencies": [],
          "scaling": { "min": 2, "max": 5, "metric": "cpu_utilization" }
        },
        {
          "name": "inventory-service",
          "responsibility": "Stock management and reservations",
          "technology": "Spring Boot 3.x",
          "database": "PostgreSQL (dedicated)",
          "apis": 10,
          "events": ["StockReserved", "StockReleased", "LowStockAlert"],
          "dependencies": [],
          "scaling": { "min": 2, "max": 8, "metric": "request_count" }
        },
        {
          "name": "payment-service",
          "responsibility": "Payment processing and reconciliation",
          "technology": "Spring Boot 3.x",
          "database": "PostgreSQL (dedicated)",
          "apis": 6,
          "events": ["PaymentProcessed", "PaymentFailed", "RefundIssued"],
          "dependencies": [],
          "scaling": { "min": 2, "max": 6, "metric": "queue_depth" }
        },
        {
          "name": "notification-service",
          "responsibility": "Email, SMS, and push notifications",
          "technology": "Node.js",
          "database": "DynamoDB",
          "apis": 4,
          "events": [],
          "dependencies": [],
          "scaling": { "min": 1, "max": 5, "metric": "queue_depth" }
        },
        {
          "name": "api-gateway",
          "responsibility": "Request routing, auth, rate limiting",
          "technology": "AWS API Gateway",
          "database": null,
          "apis": 0,
          "events": [],
          "dependencies": ["all services"]
        }
      ],
      "infrastructure": {
        "compute": "AWS ECS Fargate",
        "networking": "AWS App Mesh",
        "messaging": "Amazon SQS / SNS",
        "apiGateway": "AWS API Gateway",
        "monitoring": "AWS CloudWatch + X-Ray",
        "secrets": "AWS Secrets Manager",
        "cdn": "Amazon CloudFront"
      },
      "communicationPatterns": [
        { "type": "synchronous", "protocol": "REST/HTTP", "useCase": "Client-to-service" },
        { "type": "asynchronous", "protocol": "SQS/SNS", "useCase": "Service-to-service events" },
        { "type": "saga", "pattern": "choreography", "useCase": "Distributed transactions" }
      ]
    },
    "migrationStrategy": "strangler_fig",
    "estimatedEffort": {
      "totalWeeks": 24,
      "teamSize": 8,
      "phases": 4
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

### 5.4 Get Microservice Decomposition

Returns detailed microservice boundary recommendations with domain-driven design analysis.

**Endpoint:** `GET /api/ai/{projectId}/decomposition`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "methodology": "Domain-Driven Design (DDD)",
    "confidence": 0.85,
    "boundedContexts": [
      {
        "name": "Order Management",
        "description": "Handles the complete order lifecycle from creation to fulfillment",
        "aggregates": [
          {
            "name": "Order",
            "rootEntity": "Order",
            "entities": ["Order", "OrderItem", "OrderStatus"],
            "valueObjects": ["Money", "Address", "OrderId"]
          }
        ],
        "domainEvents": [
          "OrderPlaced",
          "OrderConfirmed",
          "OrderShipped",
          "OrderDelivered",
          "OrderCancelled"
        ],
        "sourceFiles": [
          "src/main/java/com/acme/erp/order/**",
          "src/main/java/com/acme/erp/service/OrderService.java"
        ],
        "estimatedSize": {
          "files": 34,
          "lines": 8500,
          "classes": 22
        },
        "externalDependencies": [
          { "context": "Customer Management", "type": "query", "frequency": "per_request" },
          { "context": "Inventory", "type": "command", "frequency": "per_order" },
          { "context": "Payment", "type": "command", "frequency": "per_order" }
        ]
      },
      {
        "name": "Customer Management",
        "description": "Customer profiles, preferences, and authentication",
        "aggregates": [
          {
            "name": "Customer",
            "rootEntity": "Customer",
            "entities": ["Customer", "Address", "Preference"],
            "valueObjects": ["Email", "PhoneNumber", "CustomerId"]
          }
        ],
        "domainEvents": [
          "CustomerRegistered",
          "CustomerProfileUpdated",
          "CustomerDeactivated"
        ],
        "sourceFiles": [
          "src/main/java/com/acme/erp/customer/**"
        ],
        "estimatedSize": {
          "files": 18,
          "lines": 4200,
          "classes": 12
        },
        "externalDependencies": []
      },
      {
        "name": "Inventory",
        "description": "Stock tracking, reservations, and warehouse management",
        "aggregates": [
          {
            "name": "InventoryItem",
            "rootEntity": "InventoryItem",
            "entities": ["InventoryItem", "StockReservation", "Warehouse"],
            "valueObjects": ["SKU", "Quantity", "Location"]
          }
        ],
        "domainEvents": [
          "StockReserved",
          "StockReleased",
          "StockReplenished",
          "LowStockAlert"
        ],
        "sourceFiles": [
          "src/main/java/com/acme/erp/inventory/**"
        ],
        "estimatedSize": {
          "files": 22,
          "lines": 5800,
          "classes": 16
        },
        "externalDependencies": []
      },
      {
        "name": "Payment",
        "description": "Payment processing, refunds, and financial reconciliation",
        "aggregates": [
          {
            "name": "Payment",
            "rootEntity": "Payment",
            "entities": ["Payment", "Refund", "PaymentMethod"],
            "valueObjects": ["Money", "TransactionId", "CardToken"]
          }
        ],
        "domainEvents": [
          "PaymentAuthorized",
          "PaymentCaptured",
          "PaymentFailed",
          "RefundProcessed"
        ],
        "sourceFiles": [
          "src/main/java/com/acme/erp/payment/**"
        ],
        "estimatedSize": {
          "files": 15,
          "lines": 3800,
          "classes": 10
        },
        "externalDependencies": [
          { "context": "Order Management", "type": "event", "frequency": "per_payment" }
        ]
      }
    ],
    "sharedKernel": {
      "components": ["AuditLog", "EventBus", "SecurityContext"],
      "recommendation": "Extract into shared library or implement as cross-cutting concerns via service mesh"
    },
    "antiCorruptionLayers": [
      {
        "between": ["Order Management", "Payment"],
        "reason": "Payment uses external gateway with different domain model",
        "implementation": "Adapter pattern with event translation"
      }
    ],
    "dataDecomposition": {
      "strategy": "database_per_service",
      "sharedTables": [
        {
          "table": "audit_log",
          "resolution": "Replicate via event stream to each service's local store"
        }
      ],
      "crossDomainQueries": [
        {
          "query": "Order history with customer details",
          "resolution": "API composition via BFF (Backend for Frontend)"
        }
      ]
    }
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

### 5.5 Get Migration Roadmap

Returns the AI-generated phased migration roadmap.

**Endpoint:** `GET /api/ai/{projectId}/roadmap`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "strategy": "strangler_fig",
    "totalDuration": "24 weeks",
    "teamSize": 8,
    "startDate": "2026-08-01",
    "estimatedEndDate": "2027-01-15",
    "phases": [
      {
        "id": "phase-1",
        "name": "Foundation & Quick Wins",
        "duration": "4 weeks",
        "startWeek": 1,
        "endWeek": 4,
        "objectives": [
          "Set up AWS infrastructure foundation",
          "Deploy CI/CD pipelines",
          "Extract notification service (lowest risk)",
          "Implement API gateway"
        ],
        "deliverables": [
          "Landing zone deployed",
          "CI/CD pipelines operational",
          "Notification microservice live",
          "API gateway routing traffic"
        ],
        "risks": [
          { "description": "Team unfamiliar with AWS ECS", "mitigation": "AWS training in week 1", "severity": "medium" }
        ],
        "teamAllocation": {
          "platform_engineers": 3,
          "developers": 3,
          "qa": 1,
          "devops": 1
        },
        "dependencies": []
      },
      {
        "id": "phase-2",
        "name": "Core Service Extraction",
        "duration": "8 weeks",
        "startWeek": 5,
        "endWeek": 12,
        "objectives": [
          "Extract Customer Service",
          "Extract Inventory Service",
          "Implement event-driven communication",
          "Set up service mesh"
        ],
        "deliverables": [
          "Customer Service deployed and handling traffic",
          "Inventory Service deployed and handling traffic",
          "Event bus (SQS/SNS) operational",
          "Service mesh configured"
        ],
        "risks": [
          { "description": "Data migration for customer tables", "mitigation": "Blue-green data migration with dual-write", "severity": "high" },
          { "description": "Cross-service transaction consistency", "mitigation": "Implement saga pattern", "severity": "medium" }
        ],
        "teamAllocation": {
          "platform_engineers": 2,
          "developers": 4,
          "qa": 1,
          "devops": 1
        },
        "dependencies": ["phase-1"]
      },
      {
        "id": "phase-3",
        "name": "Complex Service Migration",
        "duration": "8 weeks",
        "startWeek": 13,
        "endWeek": 20,
        "objectives": [
          "Extract Order Service (most complex)",
          "Extract Payment Service",
          "Implement distributed transactions (saga)",
          "Migrate remaining API endpoints"
        ],
        "deliverables": [
          "Order Service deployed with saga orchestration",
          "Payment Service deployed",
          "All API traffic routed through new services",
          "Monolith handling only legacy batch jobs"
        ],
        "risks": [
          { "description": "Order processing is business-critical", "mitigation": "Canary deployment with automatic rollback", "severity": "critical" },
          { "description": "Payment service requires PCI compliance", "mitigation": "Dedicated VPC with security controls", "severity": "high" }
        ],
        "teamAllocation": {
          "platform_engineers": 2,
          "developers": 4,
          "qa": 2,
          "devops": 1
        },
        "dependencies": ["phase-2"]
      },
      {
        "id": "phase-4",
        "name": "Decommission & Optimization",
        "duration": "4 weeks",
        "startWeek": 21,
        "endWeek": 24,
        "objectives": [
          "Decommission monolith",
          "Performance optimization",
          "Cost optimization",
          "Documentation and knowledge transfer"
        ],
        "deliverables": [
          "Monolith fully decommissioned",
          "Performance benchmarks met",
          "Runbooks and documentation complete",
          "Team trained on new architecture"
        ],
        "risks": [
          { "description": "Undiscovered monolith dependencies", "mitigation": "Keep monolith on standby for 2 weeks post-decommission", "severity": "medium" }
        ],
        "teamAllocation": {
          "platform_engineers": 2,
          "developers": 3,
          "qa": 2,
          "devops": 1
        },
        "dependencies": ["phase-3"]
      }
    ],
    "milestones": [
      { "name": "Infrastructure Ready", "week": 2, "phase": "phase-1" },
      { "name": "First Microservice Live", "week": 4, "phase": "phase-1" },
      { "name": "50% Traffic Migrated", "week": 12, "phase": "phase-2" },
      { "name": "100% Traffic Migrated", "week": 20, "phase": "phase-3" },
      { "name": "Monolith Decommissioned", "week": 24, "phase": "phase-4" }
    ],
    "criticalPath": ["phase-1", "phase-2", "phase-3", "phase-4"],
    "rollbackStrategy": "Each phase maintains backward compatibility. Full rollback to monolith possible until Phase 4 completion."
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

## 6. AWS Credentials (`/api/aws`)

### 6.1 Store AWS Credentials

Securely stores AWS credentials for a project.

**Endpoint:** `POST /api/aws/{projectId}/credentials`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "credentialType": "role_arn",
  "roleArn": "arn:aws:iam::123456789012:role/ModernizationPlatformRole",
  "externalId": "modernization-platform-ext-id-xyz",
  "region": "us-east-1",
  "alias": "Production Account"
}
```

**Alternative — Access Keys (less recommended):**

```json
{
  "credentialType": "access_keys",
  "accessKeyId": "AKIAIOSFODNN7EXAMPLE",
  "secretAccessKey": "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY",
  "region": "us-east-1",
  "alias": "Dev Account"
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `credentialType` | string | Yes | `role_arn`, `access_keys`, `sso` |
| `roleArn` | string | Conditional | IAM role ARN (if `credentialType` is `role_arn`) |
| `externalId` | string | No | External ID for cross-account access |
| `accessKeyId` | string | Conditional | Access key (if `credentialType` is `access_keys`) |
| `secretAccessKey` | string | Conditional | Secret key (if `credentialType` is `access_keys`) |
| `region` | string | Yes | Default AWS region |
| `alias` | string | No | Human-readable name for the credential |

#### Response — `201 Created`

```json
{
  "success": true,
  "data": {
    "credentialId": "cred-1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "credentialType": "role_arn",
    "alias": "Production Account",
    "region": "us-east-1",
    "accountId": "123456789012",
    "status": "stored",
    "validated": false,
    "createdAt": "2026-07-23T10:30:00Z"
  },
  "message": "Credentials stored securely",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Invalid credential format |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `409` | `CREDENTIALS_EXIST` | Credentials already configured (use PUT to update) |

---

### 6.2 Validate AWS Connectivity

Tests the stored credentials and validates AWS connectivity.

**Endpoint:** `POST /api/aws/{projectId}/validate`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["ecs", "ecr", "s3", "rds", "sqs", "cloudformation"],
  "validatePermissions": true
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Specific AWS services to validate access to |
| `validatePermissions` | boolean | No | Check required IAM permissions (default: true) |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "valid": true,
    "accountId": "123456789012",
    "accountAlias": "acme-production",
    "identity": "arn:aws:sts::123456789012:assumed-role/ModernizationPlatformRole/session",
    "region": "us-east-1",
    "serviceAccess": [
      { "service": "ecs", "accessible": true, "permissions": "full" },
      { "service": "ecr", "accessible": true, "permissions": "full" },
      { "service": "s3", "accessible": true, "permissions": "full" },
      { "service": "rds", "accessible": true, "permissions": "full" },
      { "service": "sqs", "accessible": true, "permissions": "full" },
      { "service": "cloudformation", "accessible": true, "permissions": "full" }
    ],
    "missingPermissions": [],
    "validatedAt": "2026-07-23T10:30:00Z"
  },
  "message": "AWS credentials validated successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_CREDENTIALS` | No credentials stored for this project |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `AWS_ACCESS_DENIED` | Credentials valid but insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `AWS_CONNECTIVITY_FAILED` | Cannot reach AWS (invalid credentials or network issue) |

---

### 6.3 List AWS Regions

Returns available AWS regions for the project's credentials.

**Endpoint:** `GET /api/aws/{projectId}/regions`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "defaultRegion": "us-east-1",
    "regions": [
      { "code": "us-east-1", "name": "US East (N. Virginia)", "enabled": true, "recommended": true },
      { "code": "us-east-2", "name": "US East (Ohio)", "enabled": true, "recommended": false },
      { "code": "us-west-1", "name": "US West (N. California)", "enabled": true, "recommended": false },
      { "code": "us-west-2", "name": "US West (Oregon)", "enabled": true, "recommended": true },
      { "code": "eu-west-1", "name": "Europe (Ireland)", "enabled": true, "recommended": false },
      { "code": "eu-central-1", "name": "Europe (Frankfurt)", "enabled": true, "recommended": false },
      { "code": "ap-southeast-1", "name": "Asia Pacific (Singapore)", "enabled": true, "recommended": false },
      { "code": "ap-northeast-1", "name": "Asia Pacific (Tokyo)", "enabled": true, "recommended": false }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_CREDENTIALS` | No credentials stored for this project |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

### 6.4 List AWS Accounts

Returns AWS accounts accessible with the project's credentials.

**Endpoint:** `GET /api/aws/{projectId}/accounts`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "accounts": [
      {
        "accountId": "123456789012",
        "alias": "acme-production",
        "environment": "production",
        "status": "active",
        "defaultRegion": "us-east-1"
      },
      {
        "accountId": "234567890123",
        "alias": "acme-staging",
        "environment": "staging",
        "status": "active",
        "defaultRegion": "us-east-1"
      },
      {
        "accountId": "345678901234",
        "alias": "acme-development",
        "environment": "development",
        "status": "active",
        "defaultRegion": "us-east-1"
      }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_CREDENTIALS` | No credentials stored for this project |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

## 7. Landing Zone (`/api/landing-zone`)

### 7.1 Configure Landing Zone

Configures the AWS landing zone parameters for the project.

**Endpoint:** `POST /api/landing-zone/{projectId}/configure`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "template": "multi_account",
  "primaryRegion": "us-east-1",
  "secondaryRegion": "us-west-2",
  "networking": {
    "vpcCidr": "10.0.0.0/16",
    "publicSubnets": 3,
    "privateSubnets": 3,
    "natGateways": 2,
    "enableVpn": false,
    "enableTransitGateway": false
  },
  "security": {
    "enableGuardDuty": true,
    "enableSecurityHub": true,
    "enableCloudTrail": true,
    "enableConfig": true,
    "sslPolicy": "ELBSecurityPolicy-TLS13-1-2-2021-06",
    "encryptionAtRest": true
  },
  "compliance": {
    "framework": "SOC2",
    "dataResidency": "us",
    "retentionDays": 365
  },
  "monitoring": {
    "enableCloudWatch": true,
    "enableXRay": true,
    "alertEmail": "ops-team@acme.com",
    "logRetentionDays": 90
  },
  "tags": {
    "Environment": "production",
    "Project": "erp-modernization",
    "CostCenter": "engineering",
    "ManagedBy": "modernization-platform"
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `template` | string | Yes | `single_account`, `multi_account`, `enterprise` |
| `primaryRegion` | string | Yes | Primary AWS region |
| `secondaryRegion` | string | No | DR/failover region |
| `networking` | object | Yes | VPC and networking configuration |
| `security` | object | No | Security service configuration |
| `compliance` | object | No | Compliance requirements |
| `monitoring` | object | No | Monitoring configuration |
| `tags` | object | No | Resource tags |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "configurationId": "lz-cfg-1a2b3c4d",
    "template": "multi_account",
    "status": "configured",
    "validationResults": {
      "valid": true,
      "warnings": [
        "Single NAT gateway is not recommended for production (consider 3 for HA)"
      ],
      "estimatedCost": "$450-650/month for infrastructure baseline"
    },
    "resources": {
      "vpc": 1,
      "subnets": 6,
      "natGateways": 2,
      "securityGroups": 8,
      "iamRoles": 12,
      "kmsKeys": 3
    },
    "configuredAt": "2026-07-23T10:30:00Z"
  },
  "message": "Landing zone configured successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `VALIDATION_ERROR` | Invalid configuration parameters |
| `400` | `NO_CREDENTIALS` | AWS credentials not configured |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `409` | `ALREADY_DEPLOYED` | Landing zone already deployed; destroy first to reconfigure |

---

### 7.2 Deploy Landing Zone

Deploys the configured landing zone to AWS.

**Endpoint:** `POST /api/landing-zone/{projectId}/deploy`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "dryRun": false,
  "autoApprove": false,
  "notifyOnComplete": true
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `dryRun` | boolean | No | Preview changes without deploying (default: false) |
| `autoApprove` | boolean | No | Skip manual approval step (default: false) |
| `notifyOnComplete` | boolean | No | Send notification when done (default: true) |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "deploymentId": "lz-dep-5e6f7a8b-9c0d-1e2f-3a4b-5c6d7e8f9a0b",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "deploying",
    "startedAt": "2026-07-23T10:30:00Z",
    "estimatedDuration": "8-15 minutes",
    "steps": [
      { "name": "validate_configuration", "status": "completed" },
      { "name": "create_vpc", "status": "in_progress" },
      { "name": "create_subnets", "status": "pending" },
      { "name": "create_nat_gateways", "status": "pending" },
      { "name": "configure_security_groups", "status": "pending" },
      { "name": "setup_iam_roles", "status": "pending" },
      { "name": "enable_security_services", "status": "pending" },
      { "name": "configure_monitoring", "status": "pending" }
    ]
  },
  "message": "Landing zone deployment initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NOT_CONFIGURED` | Landing zone not yet configured |
| `400` | `DEPLOYMENT_IN_PROGRESS` | A deployment is already in progress |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `AWS_DEPLOYMENT_FAILED` | AWS returned an error during deployment |

---

### 7.3 Get Landing Zone Status

Returns the current deployment status of the landing zone.

**Endpoint:** `GET /api/landing-zone/{projectId}/status`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "deployed",
    "deploymentId": "lz-dep-5e6f7a8b-9c0d-1e2f-3a4b-5c6d7e8f9a0b",
    "deployedAt": "2026-07-23T10:42:00Z",
    "duration": "12m 15s",
    "resources": {
      "vpc": {
        "id": "vpc-0abc123def456789",
        "cidr": "10.0.0.0/16",
        "status": "available"
      },
      "subnets": [
        { "id": "subnet-0abc1", "type": "public", "az": "us-east-1a", "cidr": "10.0.1.0/24" },
        { "id": "subnet-0abc2", "type": "public", "az": "us-east-1b", "cidr": "10.0.2.0/24" },
        { "id": "subnet-0abc3", "type": "public", "az": "us-east-1c", "cidr": "10.0.3.0/24" },
        { "id": "subnet-0def1", "type": "private", "az": "us-east-1a", "cidr": "10.0.10.0/24" },
        { "id": "subnet-0def2", "type": "private", "az": "us-east-1b", "cidr": "10.0.11.0/24" },
        { "id": "subnet-0def3", "type": "private", "az": "us-east-1c", "cidr": "10.0.12.0/24" }
      ],
      "natGateways": 2,
      "securityGroups": 8,
      "iamRoles": 12
    },
    "cloudFormationStack": "modernization-landing-zone-prj7c9e6679",
    "stackStatus": "CREATE_COMPLETE",
    "outputs": {
      "vpcId": "vpc-0abc123def456789",
      "privateSubnetIds": "subnet-0def1,subnet-0def2,subnet-0def3",
      "publicSubnetIds": "subnet-0abc1,subnet-0abc2,subnet-0abc3",
      "ecsClusterArn": "arn:aws:ecs:us-east-1:123456789012:cluster/modernization-cluster"
    },
    "healthChecks": {
      "networking": "healthy",
      "security": "healthy",
      "monitoring": "healthy"
    }
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or landing zone not deployed |

---

## 8. Infrastructure (`/api/infrastructure`)

### 8.1 Generate Terraform

Generates Terraform IaC files for the project's target architecture.

**Endpoint:** `POST /api/infrastructure/{projectId}/generate`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["order-service", "customer-service", "inventory-service", "payment-service", "notification-service"],
  "options": {
    "provider": "aws",
    "terraformVersion": "1.9",
    "backend": "s3",
    "stateBackend": {
      "bucket": "acme-terraform-state",
      "region": "us-east-1",
      "dynamodbTable": "terraform-locks"
    },
    "modules": {
      "ecs": true,
      "rds": true,
      "elasticache": false,
      "sqs": true,
      "sns": true,
      "alb": true,
      "cloudfront": false,
      "waf": true
    },
    "environments": ["dev", "staging", "production"],
    "enableDriftDetection": true
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Specific services to generate IaC for (default: all) |
| `options.provider` | string | No | Cloud provider (default: `aws`) |
| `options.terraformVersion` | string | No | Terraform version (default: `1.9`) |
| `options.backend` | string | No | State backend: `s3`, `terraform_cloud` |
| `options.modules` | object | No | Which infrastructure modules to include |
| `options.environments` | array | No | Target environments |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "generationId": "tfg-2b3c4d5e-6f7a-8b9c-0d1e-2f3a4b5c6d7e",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "generating",
    "files": [],
    "startedAt": "2026-07-23T10:30:00Z",
    "estimatedDuration": "30-60 seconds"
  },
  "message": "Terraform generation initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

**When complete (poll via status endpoint):**

```json
{
  "success": true,
  "data": {
    "generationId": "tfg-2b3c4d5e-6f7a-8b9c-0d1e-2f3a4b5c6d7e",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "completed",
    "files": [
      { "path": "terraform/main.tf", "size": 2456 },
      { "path": "terraform/variables.tf", "size": 1823 },
      { "path": "terraform/outputs.tf", "size": 945 },
      { "path": "terraform/providers.tf", "size": 312 },
      { "path": "terraform/backend.tf", "size": 245 },
      { "path": "terraform/modules/ecs/main.tf", "size": 3456 },
      { "path": "terraform/modules/rds/main.tf", "size": 2134 },
      { "path": "terraform/modules/networking/main.tf", "size": 1876 },
      { "path": "terraform/environments/dev.tfvars", "size": 567 },
      { "path": "terraform/environments/staging.tfvars", "size": 589 },
      { "path": "terraform/environments/production.tfvars", "size": 612 }
    ],
    "totalFiles": 11,
    "totalSize": "14.8 KB",
    "completedAt": "2026-07-23T10:30:45Z"
  },
  "message": "Terraform files generated successfully",
  "timestamp": "2026-07-23T10:30:45Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `ASSESSMENT_REQUIRED` | AI assessment must be completed first |
| `400` | `NO_CREDENTIALS` | AWS credentials not configured |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |

---

### 8.2 Terraform Plan

Executes `terraform plan` and returns the planned changes.

**Endpoint:** `POST /api/infrastructure/{projectId}/plan`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "environment": "production",
  "targetResources": [],
  "variables": {
    "instance_type": "t3.medium",
    "desired_count": 2
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `environment` | string | Yes | Target environment: `dev`, `staging`, `production` |
| `targetResources` | array | No | Specific resources to plan (empty = all) |
| `variables` | object | No | Override terraform variables |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "planId": "tfp-3c4d5e6f-7a8b-9c0d-1e2f-3a4b5c6d7e8f",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "environment": "production",
    "status": "planned",
    "summary": {
      "add": 23,
      "change": 0,
      "destroy": 0
    },
    "changes": [
      {
        "action": "create",
        "resource": "aws_ecs_service.order_service",
        "type": "aws_ecs_service",
        "name": "order-service",
        "attributes": {
          "desired_count": 2,
          "launch_type": "FARGATE",
          "cluster": "modernization-cluster"
        }
      },
      {
        "action": "create",
        "resource": "aws_ecs_task_definition.order_service",
        "type": "aws_ecs_task_definition",
        "name": "order-service",
        "attributes": {
          "cpu": "512",
          "memory": "1024",
          "network_mode": "awsvpc"
        }
      },
      {
        "action": "create",
        "resource": "aws_db_instance.order_service_db",
        "type": "aws_db_instance",
        "name": "order-service-db",
        "attributes": {
          "engine": "postgres",
          "engine_version": "15.4",
          "instance_class": "db.t3.medium"
        }
      }
    ],
    "estimatedCost": {
      "monthly": "$847.50",
      "breakdown": [
        { "service": "ECS Fargate", "monthly": "$234.00" },
        { "service": "RDS", "monthly": "$312.00" },
        { "service": "ALB", "monthly": "$89.50" },
        { "service": "NAT Gateway", "monthly": "$132.00" },
        { "service": "Other", "monthly": "$80.00" }
      ]
    },
    "planOutput": "Terraform will perform the following actions:\n\n  # aws_ecs_service.order_service will be created\n  + resource \"aws_ecs_service\" \"order_service\" {\n      + cluster         = \"arn:aws:ecs:us-east-1:123456789012:cluster/modernization-cluster\"\n      + desired_count   = 2\n      + launch_type     = \"FARGATE\"\n      ...\n    }\n\nPlan: 23 to add, 0 to change, 0 to destroy.",
    "createdAt": "2026-07-23T10:30:00Z",
    "expiresAt": "2026-07-23T11:30:00Z"
  },
  "message": "Terraform plan completed",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_TERRAFORM_FILES` | Terraform files not generated yet |
| `400` | `PLAN_IN_PROGRESS` | A plan is already running |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `PLAN_FAILED` | Terraform plan encountered errors |

---

### 8.3 Terraform Apply

Applies the planned Terraform changes to create/update infrastructure.

**Endpoint:** `POST /api/infrastructure/{projectId}/apply`  
**Auth Required:** Yes  
**Required Role:** `admin`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "planId": "tfp-3c4d5e6f-7a8b-9c0d-1e2f-3a4b5c6d7e8f",
  "environment": "production",
  "autoApprove": true,
  "notifyOnComplete": true
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `planId` | string | Yes | Plan ID from the plan step |
| `environment` | string | Yes | Target environment |
| `autoApprove` | boolean | No | Auto-approve apply (default: false) |
| `notifyOnComplete` | boolean | No | Send notification when done |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "applyId": "tfa-4d5e6f7a-8b9c-0d1e-2f3a-4b5c6d7e8f9a",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "planId": "tfp-3c4d5e6f-7a8b-9c0d-1e2f-3a4b5c6d7e8f",
    "environment": "production",
    "status": "applying",
    "startedAt": "2026-07-23T10:35:00Z",
    "estimatedDuration": "5-10 minutes",
    "progress": {
      "total": 23,
      "completed": 0,
      "failed": 0,
      "inProgress": 1
    }
  },
  "message": "Terraform apply initiated",
  "timestamp": "2026-07-23T10:35:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `PLAN_EXPIRED` | Plan has expired; generate a new plan |
| `400` | `APPLY_IN_PROGRESS` | An apply operation is already running |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Only admin can apply infrastructure changes |
| `404` | `NOT_FOUND` | Project or plan not found |
| `422` | `APPLY_FAILED` | Terraform apply encountered errors |

---

### 8.4 List Resources

Returns all infrastructure resources managed by Terraform for the project.

**Endpoint:** `GET /api/infrastructure/{projectId}/resources`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `environment` | string | — | Filter by environment |
| `type` | string | — | Filter by resource type (e.g., `aws_ecs_service`) |
| `status` | string | — | Filter: `active`, `creating`, `destroying`, `failed` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "totalResources": 23,
    "resources": [
      {
        "id": "aws_ecs_service.order_service",
        "type": "aws_ecs_service",
        "name": "order-service",
        "provider": "aws",
        "environment": "production",
        "status": "active",
        "arn": "arn:aws:ecs:us-east-1:123456789012:service/modernization-cluster/order-service",
        "region": "us-east-1",
        "createdAt": "2026-07-23T10:40:00Z",
        "lastModified": "2026-07-23T10:40:00Z",
        "monthlyCost": "$117.00",
        "attributes": {
          "desired_count": 2,
          "running_count": 2,
          "launch_type": "FARGATE"
        }
      },
      {
        "id": "aws_db_instance.order_service_db",
        "type": "aws_db_instance",
        "name": "order-service-db",
        "provider": "aws",
        "environment": "production",
        "status": "active",
        "arn": "arn:aws:rds:us-east-1:123456789012:db:order-service-db",
        "region": "us-east-1",
        "createdAt": "2026-07-23T10:40:00Z",
        "lastModified": "2026-07-23T10:40:00Z",
        "monthlyCost": "$156.00",
        "attributes": {
          "engine": "postgres",
          "engine_version": "15.4",
          "instance_class": "db.t3.medium",
          "allocated_storage": 100
        }
      }
    ],
    "costSummary": {
      "totalMonthly": "$847.50",
      "byService": {
        "ECS": "$468.00",
        "RDS": "$312.00",
        "Other": "$67.50"
      }
    }
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or no infrastructure deployed |

---

### 8.5 Terraform Destroy

Destroys all Terraform-managed infrastructure for the project.

**Endpoint:** `DELETE /api/infrastructure/{projectId}/destroy`  
**Auth Required:** Yes  
**Required Role:** `admin`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `environment` | string | — | Target environment (required) |
| `confirm` | string | — | Must be `DESTROY` to confirm |
| `targetResources` | string | — | Comma-separated list of specific resources to destroy |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "destroyId": "tfd-5e6f7a8b-9c0d-1e2f-3a4b-5c6d7e8f9a0b",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "environment": "production",
    "status": "destroying",
    "resourceCount": 23,
    "startedAt": "2026-07-23T10:50:00Z",
    "estimatedDuration": "5-15 minutes",
    "warning": "This will permanently destroy all infrastructure resources in the production environment"
  },
  "message": "Infrastructure destruction initiated",
  "timestamp": "2026-07-23T10:50:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `CONFIRMATION_REQUIRED` | Must pass `confirm=DESTROY` |
| `400` | `DESTROY_IN_PROGRESS` | A destroy operation is already running |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Only admin can destroy infrastructure |
| `404` | `NOT_FOUND` | Project not found or no infrastructure exists |
| `422` | `DESTROY_FAILED` | Terraform destroy encountered errors |

---

## 9. Containerization (`/api/containers`)

### 9.1 Generate Dockerfiles

Generates optimized Dockerfiles for each microservice.

**Endpoint:** `POST /api/containers/{projectId}/generate`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["order-service", "customer-service", "inventory-service", "payment-service"],
  "options": {
    "baseImage": "amazoncorretto:17-alpine",
    "multiStage": true,
    "optimizeSize": true,
    "includeHealthCheck": true,
    "securityScanning": true,
    "nonRootUser": true,
    "buildTool": "maven",
    "jvmOptions": "-XX:+UseG1GC -XX:MaxRAMPercentage=75.0"
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Specific services (default: all from decomposition) |
| `options.baseImage` | string | No | Base Docker image |
| `options.multiStage` | boolean | No | Use multi-stage builds (default: true) |
| `options.optimizeSize` | boolean | No | Optimize for image size (default: true) |
| `options.includeHealthCheck` | boolean | No | Include HEALTHCHECK instruction |
| `options.securityScanning` | boolean | No | Include Trivy scanning step |
| `options.nonRootUser` | boolean | No | Run as non-root user (default: true) |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "generatedFiles": [
      {
        "service": "order-service",
        "dockerfile": "services/order-service/Dockerfile",
        "dockerignore": "services/order-service/.dockerignore",
        "estimatedImageSize": "185 MB",
        "layers": 12
      },
      {
        "service": "customer-service",
        "dockerfile": "services/customer-service/Dockerfile",
        "dockerignore": "services/customer-service/.dockerignore",
        "estimatedImageSize": "178 MB",
        "layers": 12
      },
      {
        "service": "inventory-service",
        "dockerfile": "services/inventory-service/Dockerfile",
        "dockerignore": "services/inventory-service/.dockerignore",
        "estimatedImageSize": "182 MB",
        "layers": 12
      },
      {
        "service": "payment-service",
        "dockerfile": "services/payment-service/Dockerfile",
        "dockerignore": "services/payment-service/.dockerignore",
        "estimatedImageSize": "180 MB",
        "layers": 12
      }
    ],
    "dockerCompose": "docker-compose.yml",
    "totalServices": 4,
    "generatedAt": "2026-07-23T10:30:00Z"
  },
  "message": "Dockerfiles generated successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `DECOMPOSITION_REQUIRED` | AI decomposition must be completed first |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |

---

### 9.2 Build Container Images

Triggers building Docker images for the project's services.

**Endpoint:** `POST /api/containers/{projectId}/build`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["order-service", "customer-service"],
  "tag": "v1.0.0",
  "additionalTags": ["latest", "production"],
  "buildArgs": {
    "JAVA_VERSION": "17",
    "SPRING_PROFILES_ACTIVE": "production"
  },
  "platform": "linux/amd64",
  "cache": true,
  "scanOnBuild": true
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Services to build (default: all) |
| `tag` | string | Yes | Primary image tag |
| `additionalTags` | array | No | Additional tags to apply |
| `buildArgs` | object | No | Docker build arguments |
| `platform` | string | No | Target platform (default: `linux/amd64`) |
| `cache` | boolean | No | Use build cache (default: true) |
| `scanOnBuild` | boolean | No | Security scan after build (default: true) |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "buildId": "bld-6f7a8b9c-0d1e-2f3a-4b5c-6d7e8f9a0b1c",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "building",
    "tag": "v1.0.0",
    "startedAt": "2026-07-23T10:30:00Z",
    "estimatedDuration": "3-8 minutes",
    "builds": [
      {
        "service": "order-service",
        "status": "building",
        "progress": 25,
        "currentStep": "Downloading dependencies (step 4/12)"
      },
      {
        "service": "customer-service",
        "status": "queued",
        "progress": 0,
        "currentStep": null
      }
    ]
  },
  "message": "Container build initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_DOCKERFILES` | Dockerfiles not generated yet |
| `400` | `BUILD_IN_PROGRESS` | A build is already in progress |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `BUILD_FAILED` | Docker build failed |

---

### 9.3 Push to ECR

Pushes built images to Amazon ECR (Elastic Container Registry).

**Endpoint:** `POST /api/containers/{projectId}/push`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["order-service", "customer-service"],
  "tag": "v1.0.0",
  "registry": "123456789012.dkr.ecr.us-east-1.amazonaws.com",
  "createRepository": true,
  "immutableTags": true,
  "scanOnPush": true
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Services to push (default: all built) |
| `tag` | string | Yes | Image tag to push |
| `registry` | string | No | ECR registry URL (auto-detected from credentials) |
| `createRepository` | boolean | No | Create ECR repo if not exists (default: true) |
| `immutableTags` | boolean | No | Enable tag immutability (default: true) |
| `scanOnPush` | boolean | No | Enable ECR image scanning (default: true) |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "pushId": "psh-7a8b9c0d-1e2f-3a4b-5c6d-7e8f9a0b1c2d",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "pushing",
    "startedAt": "2026-07-23T10:35:00Z",
    "images": [
      {
        "service": "order-service",
        "repository": "123456789012.dkr.ecr.us-east-1.amazonaws.com/order-service",
        "tag": "v1.0.0",
        "status": "pushing",
        "size": "185 MB"
      },
      {
        "service": "customer-service",
        "repository": "123456789012.dkr.ecr.us-east-1.amazonaws.com/customer-service",
        "tag": "v1.0.0",
        "status": "queued",
        "size": "178 MB"
      }
    ]
  },
  "message": "Image push initiated",
  "timestamp": "2026-07-23T10:35:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_IMAGES` | No built images found for the specified tag |
| `400` | `NO_CREDENTIALS` | AWS credentials not configured |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `PUSH_FAILED` | Push to ECR failed |

---

### 9.4 List Container Images

Returns all container images associated with the project.

**Endpoint:** `GET /api/containers/{projectId}/images`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `service` | string | — | Filter by service name |
| `tag` | string | — | Filter by tag |
| `status` | string | — | Filter: `built`, `pushed`, `scanning`, `vulnerable` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "totalImages": 8,
    "images": [
      {
        "service": "order-service",
        "repository": "123456789012.dkr.ecr.us-east-1.amazonaws.com/order-service",
        "tags": ["v1.0.0", "latest", "production"],
        "digest": "sha256:abc123def456...",
        "size": "185 MB",
        "platform": "linux/amd64",
        "status": "pushed",
        "pushedAt": "2026-07-23T10:38:00Z",
        "securityScan": {
          "status": "complete",
          "critical": 0,
          "high": 0,
          "medium": 2,
          "low": 5,
          "informational": 12
        },
        "builtAt": "2026-07-23T10:34:00Z"
      },
      {
        "service": "customer-service",
        "repository": "123456789012.dkr.ecr.us-east-1.amazonaws.com/customer-service",
        "tags": ["v1.0.0", "latest", "production"],
        "digest": "sha256:def456ghi789...",
        "size": "178 MB",
        "platform": "linux/amd64",
        "status": "pushed",
        "pushedAt": "2026-07-23T10:39:00Z",
        "securityScan": {
          "status": "complete",
          "critical": 0,
          "high": 0,
          "medium": 1,
          "low": 3,
          "informational": 8
        },
        "builtAt": "2026-07-23T10:35:00Z"
      }
    ]
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

## 10. Deployment (`/api/deployment`)

### 10.1 Deploy to ECS

Deploys containerized services to Amazon ECS.

**Endpoint:** `POST /api/deployment/{projectId}/deploy`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "environment": "production",
  "services": [
    {
      "name": "order-service",
      "imageTag": "v1.0.0",
      "desiredCount": 2,
      "cpu": 512,
      "memory": 1024,
      "healthCheckPath": "/actuator/health",
      "environmentVariables": {
        "SPRING_PROFILES_ACTIVE": "production",
        "DB_HOST": "${ssm:/modernization/order-service/db-host}"
      }
    },
    {
      "name": "customer-service",
      "imageTag": "v1.0.0",
      "desiredCount": 2,
      "cpu": 256,
      "memory": 512,
      "healthCheckPath": "/actuator/health",
      "environmentVariables": {
        "SPRING_PROFILES_ACTIVE": "production"
      }
    }
  ],
  "strategy": "rolling",
  "rollbackOnFailure": true,
  "healthCheckGracePeriod": 120,
  "minimumHealthyPercent": 50,
  "maximumPercent": 200
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `environment` | string | Yes | Target environment |
| `services` | array | Yes | Services to deploy with configuration |
| `services[].name` | string | Yes | Service name |
| `services[].imageTag` | string | Yes | Image tag to deploy |
| `services[].desiredCount` | integer | Yes | Number of task instances |
| `services[].cpu` | integer | No | CPU units (256, 512, 1024, 2048, 4096) |
| `services[].memory` | integer | No | Memory in MB |
| `services[].healthCheckPath` | string | No | Health check endpoint |
| `strategy` | string | No | `rolling`, `blue_green`, `canary` (default: `rolling`) |
| `rollbackOnFailure` | boolean | No | Auto-rollback on failure (default: true) |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "deploymentId": "dep-8b9c0d1e-2f3a-4b5c-6d7e-8f9a0b1c2d3e",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "environment": "production",
    "strategy": "rolling",
    "status": "deploying",
    "startedAt": "2026-07-23T10:30:00Z",
    "services": [
      {
        "name": "order-service",
        "status": "deploying",
        "imageTag": "v1.0.0",
        "desiredCount": 2,
        "runningCount": 0,
        "pendingCount": 2
      },
      {
        "name": "customer-service",
        "status": "queued",
        "imageTag": "v1.0.0",
        "desiredCount": 2,
        "runningCount": 0,
        "pendingCount": 0
      }
    ],
    "estimatedDuration": "3-5 minutes"
  },
  "message": "Deployment initiated",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_IMAGES` | Images not pushed to ECR yet |
| `400` | `NO_INFRASTRUCTURE` | Infrastructure not deployed |
| `400` | `DEPLOYMENT_IN_PROGRESS` | A deployment is already in progress |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |
| `422` | `DEPLOYMENT_FAILED` | Deployment failed |

---

### 10.2 List ECS Services

Returns the status of all deployed ECS services.

**Endpoint:** `GET /api/deployment/{projectId}/services`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `environment` | string | — | Filter by environment |
| `status` | string | — | Filter: `running`, `deploying`, `stopped`, `failed` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "cluster": "modernization-cluster",
    "totalServices": 4,
    "services": [
      {
        "name": "order-service",
        "arn": "arn:aws:ecs:us-east-1:123456789012:service/modernization-cluster/order-service",
        "status": "ACTIVE",
        "desiredCount": 2,
        "runningCount": 2,
        "pendingCount": 0,
        "imageTag": "v1.0.0",
        "cpu": 512,
        "memory": 1024,
        "launchType": "FARGATE",
        "loadBalancer": {
          "targetGroupArn": "arn:aws:elasticloadbalancing:...:targetgroup/order-service/abc123",
          "containerPort": 8080,
          "healthStatus": "healthy"
        },
        "deployments": [
          {
            "id": "ecs-svc/123456789",
            "status": "PRIMARY",
            "desiredCount": 2,
            "runningCount": 2,
            "createdAt": "2026-07-23T10:35:00Z"
          }
        ],
        "lastDeployedAt": "2026-07-23T10:35:00Z",
        "url": "https://order-service.modernization.acme.com"
      },
      {
        "name": "customer-service",
        "arn": "arn:aws:ecs:us-east-1:123456789012:service/modernization-cluster/customer-service",
        "status": "ACTIVE",
        "desiredCount": 2,
        "runningCount": 2,
        "pendingCount": 0,
        "imageTag": "v1.0.0",
        "cpu": 256,
        "memory": 512,
        "launchType": "FARGATE",
        "loadBalancer": {
          "targetGroupArn": "arn:aws:elasticloadbalancing:...:targetgroup/customer-service/def456",
          "containerPort": 8080,
          "healthStatus": "healthy"
        },
        "lastDeployedAt": "2026-07-23T10:36:00Z",
        "url": "https://customer-service.modernization.acme.com"
      }
    ]
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or no services deployed |

---

### 10.3 Get Service Health

Returns health status and metrics for deployed services.

**Endpoint:** `GET /api/deployment/{projectId}/health`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `service` | string | — | Specific service name |
| `period` | string | `1h` | Metrics period: `5m`, `1h`, `24h`, `7d` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "overallHealth": "healthy",
    "checkedAt": "2026-07-23T10:45:00Z",
    "services": [
      {
        "name": "order-service",
        "health": "healthy",
        "uptime": "99.99%",
        "tasks": {
          "desired": 2,
          "running": 2,
          "healthy": 2,
          "unhealthy": 0
        },
        "metrics": {
          "requestsPerSecond": 145.3,
          "averageLatencyMs": 23,
          "p95LatencyMs": 89,
          "p99LatencyMs": 234,
          "errorRate": 0.02,
          "cpuUtilization": 34.5,
          "memoryUtilization": 62.1
        },
        "healthChecks": [
          { "endpoint": "/actuator/health", "status": "UP", "responseTime": 12 },
          { "endpoint": "/actuator/health/db", "status": "UP", "responseTime": 5 },
          { "endpoint": "/actuator/health/redis", "status": "UP", "responseTime": 3 }
        ],
        "recentEvents": [
          {
            "type": "task_started",
            "message": "Task abc123 started successfully",
            "timestamp": "2026-07-23T10:35:00Z"
          }
        ]
      },
      {
        "name": "customer-service",
        "health": "healthy",
        "uptime": "99.99%",
        "tasks": {
          "desired": 2,
          "running": 2,
          "healthy": 2,
          "unhealthy": 0
        },
        "metrics": {
          "requestsPerSecond": 67.8,
          "averageLatencyMs": 15,
          "p95LatencyMs": 45,
          "p99LatencyMs": 112,
          "errorRate": 0.01,
          "cpuUtilization": 22.3,
          "memoryUtilization": 48.7
        }
      }
    ],
    "alerts": []
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or no services deployed |

---

### 10.4 Rollback Deployment

Rolls back one or more services to a previous version.

**Endpoint:** `POST /api/deployment/{projectId}/rollback`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "services": ["order-service"],
  "targetVersion": "v0.9.0",
  "reason": "Performance degradation detected after v1.0.0 deployment",
  "environment": "production"
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `services` | array | No | Services to rollback (default: all) |
| `targetVersion` | string | No | Specific version to rollback to (default: previous) |
| `reason` | string | Yes | Reason for rollback |
| `environment` | string | Yes | Target environment |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "rollbackId": "rbk-9c0d1e2f-3a4b-5c6d-7e8f-9a0b1c2d3e4f",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "environment": "production",
    "status": "rolling_back",
    "startedAt": "2026-07-23T10:50:00Z",
    "services": [
      {
        "name": "order-service",
        "fromVersion": "v1.0.0",
        "toVersion": "v0.9.0",
        "status": "rolling_back"
      }
    ],
    "reason": "Performance degradation detected after v1.0.0 deployment",
    "estimatedDuration": "2-3 minutes"
  },
  "message": "Rollback initiated",
  "timestamp": "2026-07-23T10:50:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_PREVIOUS_VERSION` | No previous version available to rollback to |
| `400` | `ROLLBACK_IN_PROGRESS` | A rollback is already in progress |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project or target version not found |
| `422` | `ROLLBACK_FAILED` | Rollback operation failed |

---

## 11. CI/CD (`/api/cicd`)

### 11.1 Generate Pipelines

Generates CI/CD pipeline configurations for the project.

**Endpoint:** `POST /api/cicd/{projectId}/generate`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "provider": "aws_codepipeline",
  "services": ["order-service", "customer-service", "inventory-service", "payment-service"],
  "options": {
    "sourceProvider": "github",
    "branchStrategy": "gitflow",
    "branches": {
      "production": "main",
      "staging": "develop",
      "feature": "feature/*"
    },
    "stages": {
      "build": true,
      "unitTest": true,
      "integrationTest": true,
      "securityScan": true,
      "containerBuild": true,
      "deploy_dev": true,
      "deploy_staging": true,
      "manualApproval": true,
      "deploy_production": true
    },
    "notifications": {
      "slack": "#deployments",
      "email": "ops-team@acme.com"
    },
    "artifacts": {
      "s3Bucket": "acme-cicd-artifacts",
      "retentionDays": 30
    }
  }
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `provider` | string | Yes | `aws_codepipeline`, `github_actions`, `gitlab_ci`, `jenkins` |
| `services` | array | No | Services to generate pipelines for |
| `options.sourceProvider` | string | No | Source: `github`, `codecommit`, `bitbucket`, `gitlab` |
| `options.branchStrategy` | string | No | `gitflow`, `trunk_based`, `github_flow` |
| `options.stages` | object | No | Pipeline stages to include |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "provider": "aws_codepipeline",
    "generatedFiles": [
      {
        "service": "order-service",
        "files": [
          "cicd/order-service/buildspec.yml",
          "cicd/order-service/pipeline.tf",
          "cicd/order-service/codebuild-project.tf"
        ]
      },
      {
        "service": "customer-service",
        "files": [
          "cicd/customer-service/buildspec.yml",
          "cicd/customer-service/pipeline.tf",
          "cicd/customer-service/codebuild-project.tf"
        ]
      },
      {
        "service": "inventory-service",
        "files": [
          "cicd/inventory-service/buildspec.yml",
          "cicd/inventory-service/pipeline.tf",
          "cicd/inventory-service/codebuild-project.tf"
        ]
      },
      {
        "service": "payment-service",
        "files": [
          "cicd/payment-service/buildspec.yml",
          "cicd/payment-service/pipeline.tf",
          "cicd/payment-service/codebuild-project.tf"
        ]
      }
    ],
    "sharedFiles": [
      "cicd/shared/iam-roles.tf",
      "cicd/shared/artifact-bucket.tf",
      "cicd/shared/notifications.tf"
    ],
    "totalFiles": 15,
    "generatedAt": "2026-07-23T10:30:00Z"
  },
  "message": "CI/CD pipelines generated successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `NO_DOCKERFILES` | Container configuration required first |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project not found |

---

### 11.2 List Pipelines

Returns all CI/CD pipelines configured for the project.

**Endpoint:** `GET /api/cicd/{projectId}/pipelines`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `status` | string | — | Filter: `active`, `failed`, `disabled`, `running` |
| `service` | string | — | Filter by service name |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "totalPipelines": 4,
    "pipelines": [
      {
        "id": "pip-1a2b3c4d",
        "name": "order-service-pipeline",
        "service": "order-service",
        "provider": "aws_codepipeline",
        "status": "active",
        "lastExecution": {
          "id": "exec-abc123",
          "status": "succeeded",
          "trigger": "push",
          "branch": "main",
          "commit": "a1b2c3d",
          "startedAt": "2026-07-23T08:00:00Z",
          "completedAt": "2026-07-23T08:12:00Z",
          "duration": "12m 0s"
        },
        "stages": [
          { "name": "Source", "status": "succeeded" },
          { "name": "Build", "status": "succeeded" },
          { "name": "Test", "status": "succeeded" },
          { "name": "SecurityScan", "status": "succeeded" },
          { "name": "ContainerBuild", "status": "succeeded" },
          { "name": "Deploy-Dev", "status": "succeeded" },
          { "name": "Deploy-Staging", "status": "succeeded" },
          { "name": "ManualApproval", "status": "succeeded" },
          { "name": "Deploy-Production", "status": "succeeded" }
        ],
        "successRate": 94.5,
        "averageDuration": "11m 23s",
        "totalExecutions": 47,
        "createdAt": "2026-07-10T09:00:00Z"
      },
      {
        "id": "pip-2b3c4d5e",
        "name": "customer-service-pipeline",
        "service": "customer-service",
        "provider": "aws_codepipeline",
        "status": "active",
        "lastExecution": {
          "id": "exec-def456",
          "status": "succeeded",
          "trigger": "push",
          "branch": "main",
          "commit": "d4e5f6g",
          "startedAt": "2026-07-22T15:00:00Z",
          "completedAt": "2026-07-22T15:09:00Z",
          "duration": "9m 0s"
        },
        "successRate": 97.2,
        "averageDuration": "9m 15s",
        "totalExecutions": 36,
        "createdAt": "2026-07-10T09:00:00Z"
      }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or no pipelines configured |

---

### 11.3 Trigger Pipeline

Manually triggers a CI/CD pipeline execution.

**Endpoint:** `POST /api/cicd/{projectId}/trigger`  
**Auth Required:** Yes  
**Required Role:** `admin`, `platform_engineer`, `developer`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Request Body

```json
{
  "pipelineId": "pip-1a2b3c4d",
  "branch": "main",
  "commitId": "a1b2c3d4e5f6",
  "parameters": {
    "DEPLOY_ENV": "staging",
    "SKIP_TESTS": "false",
    "IMAGE_TAG": "v1.1.0-rc1"
  },
  "reason": "Hotfix deployment for order processing bug"
}
```

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `pipelineId` | string | Yes | Pipeline identifier |
| `branch` | string | No | Branch to build (default: pipeline's configured branch) |
| `commitId` | string | No | Specific commit to build |
| `parameters` | object | No | Override pipeline parameters |
| `reason` | string | No | Reason for manual trigger |

#### Response — `202 Accepted`

```json
{
  "success": true,
  "data": {
    "executionId": "exec-xyz789",
    "pipelineId": "pip-1a2b3c4d",
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "status": "in_progress",
    "trigger": "manual",
    "triggeredBy": "Jane Smith",
    "branch": "main",
    "startedAt": "2026-07-23T10:30:00Z",
    "currentStage": "Source",
    "reason": "Hotfix deployment for order processing bug"
  },
  "message": "Pipeline triggered successfully",
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `400` | `PIPELINE_DISABLED` | Pipeline is currently disabled |
| `400` | `EXECUTION_IN_PROGRESS` | Pipeline already running |
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `403` | `FORBIDDEN` | Insufficient permissions |
| `404` | `NOT_FOUND` | Project or pipeline not found |

---

## 12. Reports (`/api/reports`)

### 12.1 List Reports

Returns all available reports for a project.

**Endpoint:** `GET /api/reports/{projectId}`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "reports": [
      {
        "type": "executive_summary",
        "title": "Executive Summary Report",
        "description": "High-level overview of modernization assessment, costs, and timeline",
        "available": true,
        "generatedAt": "2026-07-23T09:30:00Z",
        "format": ["json", "pdf"],
        "pages": 8
      },
      {
        "type": "technical_assessment",
        "title": "Technical Assessment Report",
        "description": "Detailed code analysis, architecture review, and technical recommendations",
        "available": true,
        "generatedAt": "2026-07-23T09:30:00Z",
        "format": ["json", "pdf"],
        "pages": 24
      },
      {
        "type": "security_audit",
        "title": "Security Audit Report",
        "description": "Vulnerability assessment, dependency audit, and security recommendations",
        "available": true,
        "generatedAt": "2026-07-23T09:30:00Z",
        "format": ["json", "pdf"],
        "pages": 12
      },
      {
        "type": "migration_roadmap",
        "title": "Migration Roadmap Report",
        "description": "Phased migration plan with timelines, risks, and resource allocation",
        "available": true,
        "generatedAt": "2026-07-23T09:30:00Z",
        "format": ["json", "pdf"],
        "pages": 16
      },
      {
        "type": "cost_analysis",
        "title": "Cost Analysis Report",
        "description": "TCO comparison, AWS cost estimates, and ROI projections",
        "available": true,
        "generatedAt": "2026-07-23T09:30:00Z",
        "format": ["json", "pdf"],
        "pages": 10
      },
      {
        "type": "infrastructure",
        "title": "Infrastructure Report",
        "description": "Deployed resources, topology, and configuration details",
        "available": false,
        "generatedAt": null,
        "format": ["json", "pdf"],
        "pages": null
      }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

### 12.2 Get Specific Report

Returns the content of a specific report type.

**Endpoint:** `GET /api/reports/{projectId}/{type}`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |
| `type` | string | Report type: `executive_summary`, `technical_assessment`, `security_audit`, `migration_roadmap`, `cost_analysis`, `infrastructure` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "type": "executive_summary",
    "title": "Executive Summary - Legacy ERP Modernization",
    "generatedAt": "2026-07-23T09:30:00Z",
    "version": "1.0",
    "sections": [
      {
        "title": "Project Overview",
        "content": "The Legacy ERP system is a monolithic Java application built on Spring Boot 2.x with approximately 189,000 lines of code across 1,247 files. The system serves as the core business platform handling orders, customers, inventory, and payments."
      },
      {
        "title": "Assessment Results",
        "content": "Overall modernization readiness score: 72/100 (Grade B). The application demonstrates good code quality and reasonable separation of concerns, but has significant dependency health issues and tight coupling between modules.",
        "metrics": {
          "readinessScore": 72,
          "codeQuality": 78,
          "architectureModularity": 65,
          "dependencyHealth": 58,
          "cloudReadiness": 70,
          "dataComplexity": 68
        }
      },
      {
        "title": "Recommended Architecture",
        "content": "Decompose into 5 microservices (Order, Customer, Inventory, Payment, Notification) deployed on AWS ECS Fargate with event-driven communication via SQS/SNS."
      },
      {
        "title": "Timeline & Resources",
        "content": "Estimated 24 weeks with a team of 8 engineers, organized in 4 phases following the Strangler Fig pattern.",
        "timeline": {
          "totalWeeks": 24,
          "teamSize": 8,
          "phases": 4
        }
      },
      {
        "title": "Cost Projection",
        "content": "Estimated monthly AWS infrastructure cost: $847-1,200/month. Migration project cost: approximately $450,000 (labor + infrastructure).",
        "costs": {
          "monthlyInfrastructure": "$847-1,200",
          "migrationProject": "$450,000",
          "annualSavings": "$180,000",
          "roiMonths": 30
        }
      },
      {
        "title": "Key Risks",
        "content": "Top risks include data migration complexity, business continuity during migration, and team ramp-up on cloud-native technologies.",
        "risks": [
          { "description": "Data migration complexity", "severity": "high", "mitigation": "Blue-green data migration" },
          { "description": "Business continuity", "severity": "high", "mitigation": "Strangler fig with rollback capability" },
          { "description": "Team expertise gap", "severity": "medium", "mitigation": "AWS training program in Phase 1" }
        ]
      }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project or report not found |
| `404` | `REPORT_NOT_GENERATED` | Report type not yet generated |

---

### 12.3 Download Report PDF

Downloads the report as a PDF file.

**Endpoint:** `GET /api/reports/{projectId}/{type}/download`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |
| `type` | string | Report type |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `format` | string | `pdf` | Download format: `pdf`, `docx`, `html` |

#### Response — `200 OK`

```
Content-Type: application/pdf
Content-Disposition: attachment; filename="executive-summary-prj7c9e6679-2026-07-23.pdf"
Content-Length: 245760

<binary PDF content>
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project or report not found |
| `404` | `REPORT_NOT_GENERATED` | Report not yet generated |
| `503` | `GENERATION_IN_PROGRESS` | PDF is being generated; retry shortly |

---

## 13. Cost Estimation (`/api/cost`)

### 13.1 Get AWS Cost Estimate

Returns estimated AWS costs for the target architecture.

**Endpoint:** `GET /api/cost/{projectId}/estimate`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `environment` | string | `production` | Environment to estimate for |
| `period` | string | `monthly` | Estimate period: `monthly`, `annual` |
| `includeReserved` | boolean | false | Include reserved instance pricing |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "environment": "production",
    "period": "monthly",
    "currency": "USD",
    "totalEstimate": 1247.50,
    "confidenceLevel": "medium",
    "lastCalculated": "2026-07-23T10:30:00Z",
    "breakdown": [
      {
        "category": "Compute (ECS Fargate)",
        "service": "Amazon ECS",
        "monthlyCost": 468.00,
        "details": [
          { "resource": "order-service (2 tasks, 0.5 vCPU, 1 GB)", "cost": 146.00 },
          { "resource": "customer-service (2 tasks, 0.25 vCPU, 0.5 GB)", "cost": 73.00 },
          { "resource": "inventory-service (2 tasks, 0.5 vCPU, 1 GB)", "cost": 146.00 },
          { "resource": "payment-service (2 tasks, 0.25 vCPU, 0.5 GB)", "cost": 73.00 },
          { "resource": "notification-service (1 task, 0.25 vCPU, 0.5 GB)", "cost": 30.00 }
        ]
      },
      {
        "category": "Database (RDS)",
        "service": "Amazon RDS",
        "monthlyCost": 412.00,
        "details": [
          { "resource": "order-db (db.t3.medium, 100 GB, Multi-AZ)", "cost": 156.00 },
          { "resource": "customer-db (db.t3.small, 50 GB)", "cost": 78.00 },
          { "resource": "inventory-db (db.t3.medium, 100 GB, Multi-AZ)", "cost": 156.00 },
          { "resource": "payment-db (db.t3.small, 50 GB, encrypted)", "cost": 22.00 }
        ]
      },
      {
        "category": "Networking",
        "service": "VPC & Load Balancing",
        "monthlyCost": 189.50,
        "details": [
          { "resource": "Application Load Balancer", "cost": 22.50 },
          { "resource": "NAT Gateways (2x)", "cost": 132.00 },
          { "resource": "Data Transfer (estimated 500 GB)", "cost": 35.00 }
        ]
      },
      {
        "category": "Messaging",
        "service": "SQS / SNS",
        "monthlyCost": 45.00,
        "details": [
          { "resource": "SQS Queues (estimated 10M messages)", "cost": 40.00 },
          { "resource": "SNS Topics", "cost": 5.00 }
        ]
      },
      {
        "category": "Storage & Registry",
        "service": "S3 / ECR",
        "monthlyCost": 35.00,
        "details": [
          { "resource": "ECR Image Storage", "cost": 15.00 },
          { "resource": "S3 Artifacts & Logs", "cost": 20.00 }
        ]
      },
      {
        "category": "Monitoring & Security",
        "service": "CloudWatch / GuardDuty",
        "monthlyCost": 98.00,
        "details": [
          { "resource": "CloudWatch Logs & Metrics", "cost": 45.00 },
          { "resource": "X-Ray Tracing", "cost": 25.00 },
          { "resource": "GuardDuty", "cost": 15.00 },
          { "resource": "Secrets Manager", "cost": 13.00 }
        ]
      }
    ],
    "assumptions": [
      "Pricing based on us-east-1 On-Demand rates",
      "Estimated 500 GB monthly data transfer",
      "10 million SQS messages per month",
      "100 GB total RDS storage per database",
      "2 NAT Gateways for high availability"
    ],
    "savingsOpportunities": [
      { "description": "Use Fargate Spot for non-critical services", "potentialSavings": "$140/month" },
      { "description": "Reserved Instances for RDS (1-year)", "potentialSavings": "$165/month" },
      { "description": "Use S3 Intelligent Tiering for logs", "potentialSavings": "$8/month" }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

### 13.2 Get Cost Comparison

Returns a cost comparison between current (monolith) and target (microservices) architectures.

**Endpoint:** `GET /api/cost/{projectId}/comparison`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `period` | string | `annual` | Comparison period: `monthly`, `annual`, `3year` |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "period": "annual",
    "currency": "USD",
    "currentState": {
      "architecture": "monolithic",
      "hosting": "On-premises / Single EC2",
      "annualCost": 98400,
      "breakdown": {
        "infrastructure": 42000,
        "licensing": 18000,
        "maintenance": 24000,
        "downtime": 14400
      },
      "limitations": [
        "Cannot scale individual components",
        "4-hour deployment windows",
        "Average 2.3 incidents/month",
        "45-minute recovery time"
      ]
    },
    "targetState": {
      "architecture": "microservices",
      "hosting": "AWS ECS Fargate",
      "annualCost": 14970,
      "breakdown": {
        "compute": 5616,
        "database": 4944,
        "networking": 2274,
        "messaging": 540,
        "monitoring": 1176,
        "storage": 420
      },
      "benefits": [
        "Independent scaling per service",
        "Zero-downtime deployments",
        "Sub-minute recovery time",
        "Pay only for resources used"
      ]
    },
    "comparison": {
      "annualSavings": 83430,
      "savingsPercentage": 84.8,
      "migrationCost": 450000,
      "breakEvenMonths": 6.5,
      "threeYearROI": 287,
      "fiveYearTCO": {
        "currentState": 492000,
        "targetState": 524850,
        "note": "Target state TCO includes one-time migration cost of $450,000"
      }
    },
    "qualitativeBenefits": [
      { "category": "Agility", "description": "Deploy features independently, reduce time-to-market by 60%" },
      { "category": "Reliability", "description": "Fault isolation prevents cascading failures, 99.99% target SLA" },
      { "category": "Scalability", "description": "Auto-scale services based on demand, handle 10x traffic spikes" },
      { "category": "Developer Productivity", "description": "Smaller codebases, faster builds, independent team ownership" },
      { "category": "Innovation", "description": "Freedom to adopt best technology per service" }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found or assessment not completed |

---

## 14. Logs (`/api/logs`)

### 14.1 Get Project Logs

Returns logs for all operations performed on a project.

**Endpoint:** `GET /api/logs/{projectId}`  
**Auth Required:** Yes

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `page` | integer | 1 | Page number |
| `limit` | integer | 100 | Entries per page (max 500) |
| `level` | string | `all` | Filter: `all`, `debug`, `info`, `warn`, `error`, `fatal` |
| `source` | string | — | Filter by source: `analysis`, `ai`, `infrastructure`, `deployment`, `cicd` |
| `startTime` | string | — | ISO 8601 start time |
| `endTime` | string | — | ISO 8601 end time |
| `search` | string | — | Full-text search in log messages |

#### Response — `200 OK`

```json
{
  "success": true,
  "data": {
    "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
    "logs": [
      {
        "id": "log-001",
        "timestamp": "2026-07-23T10:30:00.123Z",
        "level": "info",
        "source": "analysis",
        "component": "repository-cloner",
        "message": "Repository cloned successfully",
        "details": {
          "repositoryUrl": "https://github.com/acme/legacy-erp.git",
          "branch": "main",
          "files": 1247,
          "duration": "32s"
        },
        "traceId": "trace-abc123"
      },
      {
        "id": "log-002",
        "timestamp": "2026-07-23T10:30:32.456Z",
        "level": "info",
        "source": "analysis",
        "component": "code-parser",
        "message": "Starting code analysis",
        "details": {
          "language": "Java",
          "files": 854,
          "parser": "tree-sitter"
        },
        "traceId": "trace-abc123"
      },
      {
        "id": "log-003",
        "timestamp": "2026-07-23T10:32:15.789Z",
        "level": "warn",
        "source": "analysis",
        "component": "dependency-scanner",
        "message": "Critical vulnerability detected in dependency",
        "details": {
          "dependency": "log4j-core",
          "version": "2.14.1",
          "cve": "CVE-2021-44228",
          "severity": "critical"
        },
        "traceId": "trace-abc123"
      },
      {
        "id": "log-004",
        "timestamp": "2026-07-23T10:35:00.321Z",
        "level": "error",
        "source": "infrastructure",
        "component": "terraform-apply",
        "message": "Resource creation failed: RDS subnet group requires at least 2 AZs",
        "details": {
          "resource": "aws_db_subnet_group.order_service",
          "error": "InvalidParameterValue",
          "suggestion": "Add subnets in at least 2 availability zones"
        },
        "traceId": "trace-def456",
        "stackTrace": "Error: creating RDS DB Subnet Group...\n  at modules/rds/main.tf:45"
      }
    ],
    "pagination": {
      "page": 1,
      "limit": 100,
      "totalItems": 342,
      "totalPages": 4,
      "hasNext": true
    }
  },
  "timestamp": "2026-07-23T10:45:00Z"
}
```

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

### 14.2 Stream Project Logs (SSE)

Streams real-time logs via Server-Sent Events (SSE).

**Endpoint:** `GET /api/logs/{projectId}/stream`  
**Auth Required:** Yes  
**Response Type:** `text/event-stream`

#### Path Parameters

| Parameter | Type | Description |
|-----------|------|-------------|
| `projectId` | string | Project UUID |

#### Query Parameters

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `level` | string | `info` | Minimum log level to stream |
| `source` | string | — | Filter by source |

#### Response — `200 OK` (SSE Stream)

```
Content-Type: text/event-stream
Cache-Control: no-cache
Connection: keep-alive
```

```
event: log
data: {"id":"log-005","timestamp":"2026-07-23T10:30:01.000Z","level":"info","source":"deployment","component":"ecs-deployer","message":"Starting deployment of order-service v1.0.0","traceId":"trace-ghi789"}

event: log
data: {"id":"log-006","timestamp":"2026-07-23T10:30:05.000Z","level":"info","source":"deployment","component":"ecs-deployer","message":"Task definition registered: order-service:12","traceId":"trace-ghi789"}

event: log
data: {"id":"log-007","timestamp":"2026-07-23T10:30:15.000Z","level":"info","source":"deployment","component":"ecs-deployer","message":"Service updated. Desired count: 2, Running: 1, Pending: 1","traceId":"trace-ghi789"}

event: log
data: {"id":"log-008","timestamp":"2026-07-23T10:30:45.000Z","level":"info","source":"deployment","component":"health-checker","message":"Health check passed for task abc123","traceId":"trace-ghi789"}

event: heartbeat
data: {"timestamp":"2026-07-23T10:31:00.000Z"}

event: log
data: {"id":"log-009","timestamp":"2026-07-23T10:31:02.000Z","level":"info","source":"deployment","component":"ecs-deployer","message":"Deployment complete. All tasks healthy.","traceId":"trace-ghi789"}

event: complete
data: {"message":"Operation completed","traceId":"trace-ghi789"}
```

#### SSE Event Types

| Event | Description |
|-------|-------------|
| `log` | A log entry |
| `heartbeat` | Keep-alive signal (every 30s) |
| `complete` | Operation finished, stream will end |
| `error` | An error occurred |

#### Error Responses

| Status | Code | Description |
|--------|------|-------------|
| `401` | `UNAUTHORIZED` | Invalid or missing token |
| `404` | `NOT_FOUND` | Project not found |

---

## 15. Common Error Responses

All endpoints may return these standard error responses:

### 400 Bad Request

```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Request validation failed",
    "details": [
      { "field": "name", "message": "Name is required" },
      { "field": "repositoryUrl", "message": "Invalid URL format" }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 401 Unauthorized

```json
{
  "success": false,
  "error": {
    "code": "TOKEN_EXPIRED",
    "message": "Access token has expired. Please refresh your token.",
    "details": []
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 403 Forbidden

```json
{
  "success": false,
  "error": {
    "code": "FORBIDDEN",
    "message": "You do not have permission to perform this action",
    "details": [
      { "required": "admin", "current": "developer" }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 404 Not Found

```json
{
  "success": false,
  "error": {
    "code": "NOT_FOUND",
    "message": "The requested resource was not found",
    "details": []
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 429 Too Many Requests

```json
{
  "success": false,
  "error": {
    "code": "RATE_LIMIT_EXCEEDED",
    "message": "Rate limit exceeded. Please retry after 60 seconds.",
    "details": [
      { "limit": 100, "window": "60s", "retryAfter": 45 }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 500 Internal Server Error

```json
{
  "success": false,
  "error": {
    "code": "INTERNAL_ERROR",
    "message": "An unexpected error occurred. Please try again later.",
    "details": [],
    "referenceId": "err-abc123def456"
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

### 503 Service Unavailable

```json
{
  "success": false,
  "error": {
    "code": "SERVICE_UNAVAILABLE",
    "message": "The service is temporarily unavailable. Please try again later.",
    "details": [
      { "service": "ai-assessment", "status": "degraded" }
    ]
  },
  "timestamp": "2026-07-23T10:30:00Z"
}
```

---

## 16. Rate Limiting

All API endpoints are rate-limited. Rate limit information is included in response headers:

```
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 97
X-RateLimit-Reset: 1690108260
X-RateLimit-Window: 60s
```

### Rate Limits by Tier

| Tier | Requests/Minute | Burst |
|------|----------------|-------|
| Free | 30 | 10 |
| Professional | 100 | 30 |
| Enterprise | 500 | 100 |

### Rate Limits by Endpoint Category

| Category | Requests/Minute | Notes |
|----------|----------------|-------|
| Authentication | 10 | Per IP address |
| Read Operations | 100 | GET requests |
| Write Operations | 50 | POST/PUT/DELETE |
| AI Assessment | 10 | Resource-intensive |
| Infrastructure Operations | 20 | AWS API limits apply |
| Log Streaming | 5 concurrent | SSE connections |

---

## 17. Pagination

List endpoints support cursor-based and offset pagination:

### Offset Pagination (Default)

```
GET /api/projects?page=2&limit=20
```

Response includes:

```json
{
  "pagination": {
    "page": 2,
    "limit": 20,
    "totalItems": 47,
    "totalPages": 3,
    "hasNext": true,
    "hasPrevious": true
  }
}
```

### Cursor-Based Pagination (For large datasets)

```
GET /api/logs/{projectId}?cursor=eyJpZCI6MTAwfQ&limit=100
```

Response includes:

```json
{
  "pagination": {
    "limit": 100,
    "nextCursor": "eyJpZCI6MjAwfQ",
    "previousCursor": "eyJpZCI6MH0",
    "hasMore": true
  }
}
```

---

## Appendix A: Webhook Events

The platform can notify external systems of events via webhooks. Configure webhooks via the settings API.

### Available Events

| Event | Description |
|-------|-------------|
| `project.created` | New project created |
| `project.deleted` | Project deleted |
| `analysis.started` | Analysis pipeline started |
| `analysis.completed` | Analysis completed successfully |
| `analysis.failed` | Analysis failed |
| `assessment.completed` | AI assessment finished |
| `infrastructure.deployed` | Infrastructure deployed |
| `infrastructure.destroyed` | Infrastructure destroyed |
| `deployment.started` | Service deployment started |
| `deployment.completed` | Deployment successful |
| `deployment.failed` | Deployment failed |
| `deployment.rolledback` | Rollback executed |
| `pipeline.succeeded` | CI/CD pipeline passed |
| `pipeline.failed` | CI/CD pipeline failed |
| `alert.triggered` | Health alert triggered |

### Webhook Payload Format

```json
{
  "id": "evt-1a2b3c4d",
  "event": "deployment.completed",
  "projectId": "prj-7c9e6679-7425-40de-944b-e07fc1f90ae7",
  "timestamp": "2026-07-23T10:35:00Z",
  "data": {
    "deploymentId": "dep-8b9c0d1e",
    "environment": "production",
    "services": ["order-service", "customer-service"],
    "version": "v1.0.0"
  },
  "signature": "sha256=abc123..."
}
```

---

## Appendix B: SDK Examples

### cURL

```bash
# Login
curl -X POST https://api.modernization-platform.io/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "developer@company.com", "password": "SecureP@ss123!"}'

# Create Project
curl -X POST https://api.modernization-platform.io/api/projects \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Legacy ERP Migration",
    "repositoryUrl": "https://github.com/acme/legacy-erp.git",
    "sourceLanguage": "Java",
    "targetArchitecture": "microservices",
    "targetPlatform": "AWS ECS"
  }'

# Trigger Analysis
curl -X POST https://api.modernization-platform.io/api/projects/prj-7c9e6679/analyze \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"analysisType": "full"}'

# Stream Logs (SSE)
curl -N https://api.modernization-platform.io/api/logs/prj-7c9e6679/stream \
  -H "Authorization: Bearer <token>"
```

### Python

```python
import requests

BASE_URL = "https://api.modernization-platform.io/api"

# Login
response = requests.post(f"{BASE_URL}/auth/login", json={
    "email": "developer@company.com",
    "password": "SecureP@ss123!"
})
token = response.json()["data"]["tokens"]["accessToken"]
headers = {"Authorization": f"Bearer {token}"}

# Create Project
project = requests.post(f"{BASE_URL}/projects", headers=headers, json={
    "name": "Legacy ERP Migration",
    "repositoryUrl": "https://github.com/acme/legacy-erp.git",
    "sourceLanguage": "Java",
    "targetArchitecture": "microservices",
    "targetPlatform": "AWS ECS"
}).json()

project_id = project["data"]["id"]

# Trigger Analysis
requests.post(f"{BASE_URL}/projects/{project_id}/analyze", headers=headers, json={
    "analysisType": "full"
})

# Get Recommendations
recommendations = requests.get(
    f"{BASE_URL}/ai/{project_id}/recommendations",
    headers=headers
).json()
```

### JavaScript/TypeScript

```typescript
const BASE_URL = "https://api.modernization-platform.io/api";

// Login
const loginResponse = await fetch(`${BASE_URL}/auth/login`, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({
    email: "developer@company.com",
    password: "SecureP@ss123!"
  })
});
const { data: { tokens } } = await loginResponse.json();

const headers = {
  "Authorization": `Bearer ${tokens.accessToken}`,
  "Content-Type": "application/json"
};

// Create Project
const projectResponse = await fetch(`${BASE_URL}/projects`, {
  method: "POST",
  headers,
  body: JSON.stringify({
    name: "Legacy ERP Migration",
    repositoryUrl: "https://github.com/acme/legacy-erp.git",
    sourceLanguage: "Java",
    targetArchitecture: "microservices",
    targetPlatform: "AWS ECS"
  })
});
const project = await projectResponse.json();

// Stream Logs (SSE)
const eventSource = new EventSource(
  `${BASE_URL}/logs/${project.data.id}/stream`,
  { headers: { "Authorization": `Bearer ${tokens.accessToken}` } }
);

eventSource.addEventListener("log", (event) => {
  const log = JSON.parse(event.data);
  console.log(`[${log.level}] ${log.message}`);
});
```

---

*Document generated: 2026-07-23 | API Version: 1.0.0 | Platform: AI-Powered Application Modernization Platform*
