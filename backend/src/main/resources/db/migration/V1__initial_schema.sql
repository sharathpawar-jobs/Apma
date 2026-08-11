-- V1__initial_schema.sql
-- AI-Powered Application Modernization Platform - Initial Database Schema

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Users table
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    cognito_sub VARCHAR(255) UNIQUE,
    email VARCHAR(255) NOT NULL UNIQUE,
    full_name VARCHAR(255),
    organization_id VARCHAR(255),
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    is_active BOOLEAN NOT NULL DEFAULT true,
    last_login_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_cognito_sub ON users(cognito_sub);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_organization ON users(organization_id);

-- Projects table
CREATE TABLE projects (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    repository_url VARCHAR(1024) NOT NULL,
    branch VARCHAR(255) DEFAULT 'main',
    status VARCHAR(50) NOT NULL DEFAULT 'CREATED',
    source_technology VARCHAR(50),
    owner_id VARCHAR(255),
    organization_id VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_projects_owner ON projects(owner_id);
CREATE INDEX idx_projects_org ON projects(organization_id);
CREATE INDEX idx_projects_status ON projects(status);

-- Analysis Results table
CREATE TABLE analysis_results (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    total_files INTEGER,
    total_lines_of_code BIGINT,
    primary_language VARCHAR(100),
    language_breakdown JSONB,
    dependencies JSONB,
    frameworks_detected JSONB,
    complexity_score DOUBLE PRECISION,
    database_type VARCHAR(100),
    has_tests BOOLEAN,
    test_coverage_percent DOUBLE PRECISION,
    api_endpoints JSONB,
    architecture_pattern JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_analysis_project ON analysis_results(project_id);

-- Assessments table
CREATE TABLE assessments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    modernization_strategy VARCHAR(50),
    readiness_score DOUBLE PRECISION,
    estimated_effort_weeks INTEGER,
    risk_level VARCHAR(50),
    summary TEXT,
    target_architecture JSONB,
    migration_phases JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_assessments_project ON assessments(project_id);

-- Recommendations table
CREATE TABLE recommendations (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    assessment_id UUID NOT NULL REFERENCES assessments(id) ON DELETE CASCADE,
    title VARCHAR(500) NOT NULL,
    description TEXT,
    category VARCHAR(50),
    priority VARCHAR(50),
    effort_estimate VARCHAR(100),
    aws_services VARCHAR(500),
    is_automated BOOLEAN DEFAULT false,
    sort_order INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_recommendations_assessment ON recommendations(assessment_id);

-- Deployments table
CREATE TABLE deployments (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    environment VARCHAR(50),
    terraform_plan_url VARCHAR(1024),
    terraform_state_url VARCHAR(1024),
    resource_outputs JSONB,
    deployed_services JSONB,
    ecs_cluster_arn VARCHAR(500),
    alb_dns_name VARCHAR(500),
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    error_message TEXT,
    initiated_by VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_deployments_project ON deployments(project_id);
CREATE INDEX idx_deployments_status ON deployments(status);

-- Infrastructure Configurations table
CREATE TABLE infrastructure_configs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    environment VARCHAR(50) NOT NULL,
    config_type VARCHAR(50) NOT NULL,
    terraform_code TEXT NOT NULL,
    variables JSONB,
    is_active BOOLEAN DEFAULT true,
    version INTEGER DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_infra_configs_project ON infrastructure_configs(project_id);

-- Container Configurations table
CREATE TABLE container_configs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    dockerfile_content TEXT,
    docker_compose_content TEXT,
    ecs_task_definition JSONB,
    container_port INTEGER DEFAULT 8080,
    health_check_path VARCHAR(255) DEFAULT '/health',
    cpu INTEGER DEFAULT 512,
    memory INTEGER DEFAULT 1024,
    environment_variables JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_container_configs_project ON container_configs(project_id);

-- CI/CD Pipeline Configurations table
CREATE TABLE cicd_pipelines (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    pipeline_type VARCHAR(50) NOT NULL DEFAULT 'CODEPIPELINE',
    pipeline_name VARCHAR(255),
    pipeline_arn VARCHAR(500),
    buildspec_content TEXT,
    pipeline_definition JSONB,
    source_config JSONB,
    build_config JSONB,
    deploy_config JSONB,
    status VARCHAR(50) DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cicd_project ON cicd_pipelines(project_id);

-- Cost Estimates table
CREATE TABLE cost_estimates (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    current_monthly_cost JSONB,
    projected_monthly_cost JSONB,
    annual_savings DOUBLE PRECISION,
    savings_percent DOUBLE PRECISION,
    break_even_months INTEGER,
    assumptions JSONB,
    detailed_breakdown JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cost_estimates_project ON cost_estimates(project_id);

-- Artifacts table (stored files: Dockerfiles, terraform, buildspecs)
CREATE TABLE artifacts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    project_id UUID NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    artifact_type VARCHAR(50) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    s3_key VARCHAR(1024),
    content TEXT,
    content_hash VARCHAR(64),
    size_bytes BIGINT,
    metadata JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_artifacts_project ON artifacts(project_id);
CREATE INDEX idx_artifacts_type ON artifacts(artifact_type);

-- Audit Logs table
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID REFERENCES users(id),
    project_id UUID REFERENCES projects(id) ON DELETE SET NULL,
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(100),
    resource_id UUID,
    details JSONB,
    ip_address VARCHAR(45),
    user_agent VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_user ON audit_logs(user_id);
CREATE INDEX idx_audit_logs_project ON audit_logs(project_id);
CREATE INDEX idx_audit_logs_action ON audit_logs(action);
CREATE INDEX idx_audit_logs_created ON audit_logs(created_at);

-- Create updated_at trigger function
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE 'plpgsql';

-- Apply updated_at triggers
CREATE TRIGGER update_users_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_projects_updated_at BEFORE UPDATE ON projects
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_deployments_updated_at BEFORE UPDATE ON deployments
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_infra_configs_updated_at BEFORE UPDATE ON infrastructure_configs
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_container_configs_updated_at BEFORE UPDATE ON container_configs
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_cicd_pipelines_updated_at BEFORE UPDATE ON cicd_pipelines
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
