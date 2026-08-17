package com.modernize.platform.service;

import com.modernize.platform.dto.TerraformGenerationResult;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Assessment;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;

// APMA's Terraform generator. This produces a complete, review-ready
// Infrastructure-as-Code package for the customer to run themselves in
// their own AWS account - it never runs terraform apply, never collects AWS
// deployment credentials, and never provisions anything. See generateReadme()
// for the exact positioning statement shown to the customer.
@Service
@RequiredArgsConstructor
@Slf4j
public class TerraformService {

    private final ProjectRepository projectRepository;
    private final AssessmentRepository assessmentRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final AppStackDetector appStackDetector;
    private final DockerfileService dockerfileService;
    private final CostEstimationService costEstimationService;

    @Value("${aws.region:ap-south-1}")
    private String awsRegion;

    // Mirrors AIAssessmentService.FIXED_CORE_SERVICES - always provisioned
    // regardless of what the assessment recommends.
    private static final Set<String> FIXED_CORE_SERVICES = Set.of(
            "VPC", "ALB", "ECS_FARGATE", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
            "S3", "CLOUDFRONT", "CLOUDWATCH");

    /**
     * Generates the full Deployment-Ready Package: Terraform files, a static
     * validation pass, a security review of the generated configuration, an
     * architecture-consistency check against the project's selected target
     * platform, and a README tying it all together. Also records (for real,
     * on the Project row) that a package now exists - see
     * Project.terraformGeneratedAt.
     * <p>
     * The module set here (vpc/ecr/alb/ecs/database/cache/storage/cdn/monitoring)
     * is intentionally kept in lockstep with the "targetArchitecture" keys the AI
     * assessment produces (compute/database/cache/storage/cdn/monitoring) - see
     * AIAssessmentService's prompt template. If that template changes, this needs
     * to change with it, or the generated infrastructure stops matching what the
     * assessment told the user they'd get.
     */
    public TerraformGenerationResult generateTerraform(UUID projectId, String environment) {
        log.info("Generating Deployment-Ready Package for project {} in env {}", projectId, environment);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        Assessment assessment = assessmentRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment for project", projectId));

        AnalysisResult analysis = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElse(null);

        AppStack appStack = appStackDetector.detect(project, analysis);
        Set<String> recommendedServices = extractRecommendedServices(assessment);
        String projectName = project.getName().toLowerCase().replaceAll("[^a-z0-9]", "-");
        boolean needsArchiveProvider = recommendedServices.contains("LAMBDA");

        // LinkedHashMap so the file tabs/zip order in the UI stays predictable
        // instead of following HashMap's undefined iteration order.
        Map<String, String> terraformFiles = new LinkedHashMap<>();

        terraformFiles.put("versions.tf", generateVersionsTf(needsArchiveProvider));
        terraformFiles.put("providers.tf", generateProvidersTf(projectName, environment));
        terraformFiles.put("main.tf", generateMainTf());
        terraformFiles.put("networking.tf", generateNetworkingTf(recommendedServices));
        terraformFiles.put("compute.tf", generateComputeTf());
        terraformFiles.put("database.tf", generateDatabaseTf());
        terraformFiles.put("storage.tf", generateStorageTf());
        terraformFiles.put("monitoring.tf", generateMonitoringTf());

        String securityTf = generateSecurityTf(recommendedServices);
        if (!securityTf.isBlank()) {
            terraformFiles.put("security.tf", securityTf);
        }
        String integrationTf = generateIntegrationTf(recommendedServices);
        if (!integrationTf.isBlank()) {
            terraformFiles.put("integration.tf", integrationTf);
        }
        String aiTf = generateAiTf(recommendedServices);
        if (!aiTf.isBlank()) {
            terraformFiles.put("ai.tf", aiTf);
        }

        terraformFiles.put("variables.tf", generateVariablesTf(environment, appStack, recommendedServices));
        terraformFiles.put("outputs.tf", generateOutputsTf(recommendedServices));
        terraformFiles.put("terraform.tfvars.example", generateTfvars(project, environment));
        terraformFiles.put("Dockerfile", dockerfileService.generate(appStack));
        if (recommendedServices.contains("LAMBDA")) {
            terraformFiles.put("lambda-src/handler.py", generateLambdaStarterHandler());
        }

        int resourceCount = countGeneratedResources(terraformFiles);
        TerraformGenerationResult.ValidationResult validation = validateTerraform(terraformFiles);
        List<TerraformGenerationResult.SecurityFinding> securityFindings = scanTerraformSecurity(terraformFiles);

        boolean architectureConsistent = project.getTargetPlatform() == Project.ComputePlatform.ECS_FARGATE;
        String architectureNote = architectureConsistent
                ? "Consistent - this package matches your selected target platform (Amazon ECS Fargate)."
                : "Terraform generation for " + platformLabel(project.getTargetPlatform())
                        + " isn't automated yet. This package reflects the Amazon ECS Fargate baseline, not your "
                        + "selected target platform - review the Target Architecture page for the intended design.";

        terraformFiles.put("README.md", generateReadme(
                project, environment, resourceCount, validation, securityFindings,
                architectureConsistent, architectureNote, recommendedServices));

        project.setTerraformGeneratedAt(LocalDateTime.now());
        project.setTerraformResourceCount(resourceCount);
        project.setTerraformValidated("PASS".equals(validation.status()));
        projectRepository.save(project);

        return new TerraformGenerationResult(
                terraformFiles, resourceCount, validation, securityFindings,
                architectureConsistent, architectureNote,
                new ArrayList<>(recommendedServices), new ArrayList<>(FIXED_CORE_SERVICES));
    }

    private String platformLabel(Project.ComputePlatform platform) {
        return switch (platform) {
            case EKS -> "Amazon EKS (Kubernetes)";
            case LAMBDA -> "AWS Lambda (serverless)";
            case ECS_FARGATE -> "Amazon ECS (Fargate)";
        };
    }

    // Reads the enum-validated service list AIAssessmentService already
    // filtered against the known catalog (see AIAssessmentService.
    // extractDetailedFindings). Defensive fallback to the fixed core for
    // assessments generated before this feature existed (detailedFindings
    // null) or any unexpected shape.
    @SuppressWarnings("unchecked")
    private Set<String> extractRecommendedServices(Assessment assessment) {
        Map<String, Object> details = assessment.getDetailedFindings();
        Set<String> services = new LinkedHashSet<>(FIXED_CORE_SERVICES);
        if (details != null && details.get("awsServicesRecommended") instanceof List<?> list) {
            for (Object item : list) {
                services.add(String.valueOf(item).toUpperCase().trim());
            }
        }
        return services;
    }

    private String generateLambdaStarterHandler() {
        return """
                # TEMPLATE ONLY - replace with your real function code.
                # Matches the default handler/runtime in terraform-modules/lambda
                # (var.handler = "handler.lambda_handler", var.runtime = "python3.12").
                # If you change language/runtime, update those variables to match.

                def lambda_handler(event, context):
                    return {
                        "statusCode": 200,
                        "body": "OK - replace this handler with your real function code",
                    }
                """;
    }

    // ---- Root configuration files -----------------------------------------

    private String generateVersionsTf(boolean needsArchiveProvider) {
        String archiveProviderBlock = needsArchiveProvider ? """

                    archive = {
                      source  = "hashicorp/archive"
                      version = "~> 2.4"
                    }""" : "";

        return String.format("""
                terraform {
                  required_version = ">= 1.6.0"
                  required_providers {
                    aws = {
                      source  = "hashicorp/aws"
                      version = "~> 5.30"
                    }
                    random = {
                      source  = "hashicorp/random"
                      version = "~> 3.6"
                    }%s
                  }
                }
                """, archiveProviderBlock);
    }

    private String generateProvidersTf(String projectName, String env) {
        return String.format("""
                # CUSTOMIZE THIS: create your own S3 bucket + DynamoDB lock table
                # first (see the migration guide's "Create Your Own Terraform
                # Backend" step), then replace the bucket name below - or run
                # `terraform init -backend-config="bucket=YOUR_BUCKET_NAME"`
                # instead of editing this file. This can NOT be your own AWS
                # account's default state bucket from another project, and it
                # is never APMA's own bucket - every downloaded package needs
                # its own.
                terraform {
                  backend "s3" {
                    bucket = "REPLACE_WITH_YOUR_OWN_TERRAFORM_STATE_BUCKET"
                    key    = "%s/%s/terraform.tfstate"
                    region = var.aws_region
                  }
                }

                provider "aws" {
                  region = var.aws_region
                  default_tags {
                    tags = {
                      Project     = var.project_name
                      Environment = var.environment
                      ManagedBy   = "terraform"
                      Platform    = "modernize"
                    }
                  }
                }
                """, projectName, env);
    }

    private String generateMainTf() {
        return """
                # Root Terraform configuration generated by APMA.
                #
                # APMA prepares everything required for AWS deployment. The customer
                # retains control of deployment and executes this Infrastructure as
                # Code within their own AWS account - APMA never runs terraform apply
                # and never has access to your AWS credentials. See README.md for the
                # full deployment-readiness package and step-by-step instructions.
                #
                # Configuration is split by concern across the .tf files in this same
                # directory (networking.tf, compute.tf, database.tf, storage.tf,
                # monitoring.tf, and conditionally security.tf/integration.tf/ai.tf) -
                # Terraform loads every .tf file in a directory as one configuration,
                # so this split is purely for readability, not a module boundary.

                locals {
                  name_prefix = "${var.project_name}-${var.environment}"
                }
                """;
    }

    private String generateNetworkingTf(Set<String> recommendedServices) {
        return """
                module "vpc" {
                  source = "../../terraform-modules/vpc"

                  project_name = var.project_name
                  environment  = var.environment
                  vpc_cidr     = var.vpc_cidr
                }

                # Shared app security group. Created once here (rather than inside the
                # ecs module) so the database/cache modules can allow ingress from it
                # without creating a circular module dependency with ecs (which in turn
                # needs the database's secret ARN to wire up credentials).
                resource "aws_security_group" "app" {
                  name_prefix = "${local.name_prefix}-app-"
                  vpc_id      = module.vpc.vpc_id

                  ingress {
                    from_port       = var.container_port
                    to_port         = var.container_port
                    protocol        = "tcp"
                    security_groups = [module.alb.security_group_id]
                    description     = "From ALB"
                  }

                  egress {
                    from_port   = 0
                    to_port     = 0
                    protocol    = "-1"
                    cidr_blocks = ["0.0.0.0/0"]
                  }

                  tags = {
                    Name = "${local.name_prefix}-app-sg"
                  }
                }

                module "cdn" {
                  source = "../../terraform-modules/cloudfront"

                  project_name = var.project_name
                  environment  = var.environment
                  alb_dns_name = module.alb.dns_name
                  price_class  = var.cloudfront_price_class
                }
                """;
    }

    private String generateComputeTf() {
        return """
                module "ecr" {
                  source = "../../terraform-modules/ecr"

                  project_name = var.project_name
                  environment  = var.environment
                }

                module "alb" {
                  source = "../../terraform-modules/alb"

                  project_name      = var.project_name
                  environment       = var.environment
                  vpc_id            = module.vpc.vpc_id
                  public_subnet_ids = module.vpc.public_subnet_ids
                  health_check_path = var.health_check_path
                }

                module "ecs" {
                  source = "../../terraform-modules/ecs"

                  project_name          = var.project_name
                  environment           = var.environment
                  vpc_id                = module.vpc.vpc_id
                  private_subnet_ids    = module.vpc.private_subnet_ids
                  security_group_id     = aws_security_group.app.id
                  alb_target_group_arn  = module.alb.target_group_arn
                  ecr_repository_url    = module.ecr.repository_url
                  container_port        = var.container_port
                  health_check_path     = var.health_check_path
                  cpu                   = var.cpu
                  memory                = var.memory
                  desired_count          = var.desired_count

                  environment_variables = [
                    { name = "DB_HOST", value = module.database.cluster_endpoint },
                    { name = "DB_PORT", value = tostring(module.database.port) },
                    { name = "DB_NAME", value = var.database_name },
                    { name = "REDIS_HOST", value = module.cache.primary_endpoint_address },
                    { name = "REDIS_PORT", value = tostring(module.cache.port) },
                    { name = "S3_BUCKET", value = module.storage.bucket_name },
                  ]
                  secrets = [
                    { name = "DB_USERNAME", valueFrom = "${module.database.secret_arn}:username::" },
                    { name = "DB_PASSWORD", valueFrom = "${module.database.secret_arn}:password::" },
                  ]
                  secrets_manager_arns = [module.database.secret_arn]
                }
                """;
    }

    private String generateDatabaseTf() {
        return """
                module "database" {
                  source = "../../terraform-modules/aurora-postgresql"

                  project_name           = var.project_name
                  environment            = var.environment
                  vpc_id                 = module.vpc.vpc_id
                  private_subnet_ids     = module.vpc.private_subnet_ids
                  ecs_security_group_id  = aws_security_group.app.id
                  engine_version         = var.db_engine_version
                  database_name          = var.database_name
                  min_capacity_acu       = var.db_min_capacity_acu
                  max_capacity_acu       = var.db_max_capacity_acu
                  instance_count         = var.db_instance_count
                }

                module "cache" {
                  source = "../../terraform-modules/redis"

                  project_name           = var.project_name
                  environment            = var.environment
                  vpc_id                 = module.vpc.vpc_id
                  private_subnet_ids     = module.vpc.private_subnet_ids
                  ecs_security_group_id  = aws_security_group.app.id
                  node_type              = var.redis_node_type
                  num_cache_nodes        = var.redis_num_nodes
                }
                """;
    }

    private String generateStorageTf() {
        return """
                module "storage" {
                  source = "../../terraform-modules/s3"

                  project_name      = var.project_name
                  environment       = var.environment
                  enable_versioning = var.s3_enable_versioning
                }
                """;
    }

    private String generateMonitoringTf() {
        return """
                module "monitoring" {
                  source = "../../terraform-modules/monitoring"

                  project_name     = var.project_name
                  environment      = var.environment
                  aws_region       = var.aws_region
                  ecs_cluster_name = module.ecs.cluster_name
                  ecs_service_name = module.ecs.service_name
                  alb_arn_suffix   = module.alb.arn_suffix
                  sns_topic_arn    = var.sns_topic_arn
                }
                """;
    }

    // Only emitted when at least one of WAF/KMS was actually recommended -
    // an empty security.tf would be noise, not signal.
    private String generateSecurityTf(Set<String> recommendedServices) {
        StringBuilder sb = new StringBuilder();
        if (recommendedServices.contains("WAF")) {
            sb.append("""
                    module "waf" {
                      source = "../../terraform-modules/waf"

                      project_name = var.project_name
                      environment  = var.environment
                      alb_arn      = module.alb.alb_arn
                    }
                    """);
        }
        if (recommendedServices.contains("KMS")) {
            if (!sb.isEmpty()) sb.append("\n");
            sb.append("""
                    module "encryption_key" {
                      source = "../../terraform-modules/kms"

                      project_name = var.project_name
                      environment  = var.environment
                    }
                    """);
        }
        return sb.toString();
    }

    // Only emitted when at least one messaging/workflow service was
    // recommended.
    private String generateIntegrationTf(Set<String> recommendedServices) {
        StringBuilder sb = new StringBuilder();
        if (recommendedServices.contains("SQS")) {
            sb.append("""
                    module "queue" {
                      source = "../../terraform-modules/sqs"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        if (recommendedServices.contains("SNS")) {
            sb.append("""
                    module "notifications" {
                      source = "../../terraform-modules/sns"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        if (recommendedServices.contains("EVENTBRIDGE")) {
            sb.append("""
                    module "event_bus" {
                      source = "../../terraform-modules/eventbridge"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        if (recommendedServices.contains("STEP_FUNCTIONS")) {
            sb.append("""
                    module "workflow" {
                      source = "../../terraform-modules/step-functions"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        if (recommendedServices.contains("DYNAMODB")) {
            sb.append("""
                    module "nosql_table" {
                      source = "../../terraform-modules/dynamodb"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        if (recommendedServices.contains("LAMBDA")) {
            sb.append("""
                    module "function" {
                      source = "../../terraform-modules/lambda"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        return sb.toString().stripTrailing();
    }

    private String generateAiTf(Set<String> recommendedServices) {
        boolean wantsAiServices = recommendedServices.contains("BEDROCK")
                || recommendedServices.contains("TEXTRACT")
                || recommendedServices.contains("COMPREHEND")
                || recommendedServices.contains("TRANSCRIBE");
        if (!wantsAiServices) return "";

        return """
                module "ai_services" {
                  source = "../../terraform-modules/ai-services"

                  project_name        = var.project_name
                  environment         = var.environment
                  ecs_task_role_name  = module.ecs.task_role_name
                }
                """;
    }

    private String generateVariablesTf(String env, AppStack appStack, Set<String> recommendedServices) {
        Set<String> additional = new TreeSet<>(recommendedServices);
        additional.removeAll(FIXED_CORE_SERVICES);
        String additionalServicesComment = additional.isEmpty()
                ? "# No additional AWS services beyond the fixed core were recommended for this app."
                : "# Additional AWS services recommended for this app, provisioned by the\n"
                        + "# conditional module blocks (security.tf/integration.tf/ai.tf): " + String.join(", ", additional);

        return String.format("""
                %s

                variable "aws_region" {
                  description = "AWS region"
                  type        = string
                  default     = "%s"
                }

                variable "project_name" {
                  description = "Project name"
                  type        = string
                }

                variable "environment" {
                  description = "Environment (dev, uat, prod)"
                  type        = string
                }

                variable "vpc_cidr" {
                  description = "VPC CIDR block"
                  type        = string
                  default     = "10.0.0.0/16"
                }

                variable "container_port" {
                  description = "Container port"
                  type        = number
                  default     = 8080
                }

                variable "health_check_path" {
                  description = "Health check path - defaulted based on the detected framework (see AppStackDetector). Verify it matches your app's actual health endpoint before applying."
                  type        = string
                  default     = "%s"
                }

                variable "cpu" {
                  description = "ECS task CPU units"
                  type        = number
                  default     = 512
                }

                variable "memory" {
                  description = "ECS task memory (MB)"
                  type        = number
                  default     = 1024
                }

                variable "desired_count" {
                  description = "Number of ECS tasks"
                  type        = number
                  default     = 2
                }

                # Database (Aurora PostgreSQL Serverless v2)
                variable "db_engine_version" {
                  description = "Aurora PostgreSQL engine version"
                  type        = string
                  default     = "16.4"
                }

                variable "db_min_capacity_acu" {
                  description = "Aurora Serverless v2 minimum capacity (ACUs)"
                  type        = number
                  default     = 0.5
                }

                variable "db_max_capacity_acu" {
                  description = "Aurora Serverless v2 maximum capacity (ACUs)"
                  type        = number
                  default     = 2
                }

                variable "db_instance_count" {
                  description = "Number of Aurora instances (1 = single instance, 2+ adds reader replicas)"
                  type        = number
                  default     = 1
                }

                variable "database_name" {
                  description = "Database name"
                  type        = string
                  default     = "appdb"
                }

                # Cache (ElastiCache Redis)
                variable "redis_node_type" {
                  description = "ElastiCache node type"
                  type        = string
                  default     = "cache.t3.micro"
                }

                variable "redis_num_nodes" {
                  description = "Number of Redis cache nodes (1 = single node, 2+ enables automatic failover)"
                  type        = number
                  default     = 1
                }

                # Storage (S3)
                variable "s3_enable_versioning" {
                  description = "Enable S3 bucket versioning"
                  type        = bool
                  default     = true
                }

                # CDN (CloudFront)
                variable "cloudfront_price_class" {
                  description = "CloudFront price class (PriceClass_100 = cheapest, US/Canada/Europe only)"
                  type        = string
                  default     = "PriceClass_100"
                }

                # Monitoring (CloudWatch)
                variable "sns_topic_arn" {
                  description = "Optional SNS topic ARN for alarm notifications. Leave blank to skip - alarms/dashboard still work without it."
                  type        = string
                  default     = ""
                }
                """, additionalServicesComment, awsRegion, appStack.healthCheckPath());
    }

    private String generateOutputsTf(Set<String> recommendedServices) {
        StringBuilder outputs = new StringBuilder("""
                output "vpc_id" {
                  description = "VPC ID"
                  value       = module.vpc.vpc_id
                }

                output "alb_dns_name" {
                  description = "ALB DNS name"
                  value       = module.alb.dns_name
                }

                output "ecr_repository_url" {
                  description = "ECR repository URL"
                  value       = module.ecr.repository_url
                }

                output "ecs_cluster_arn" {
                  description = "ECS cluster ARN"
                  value       = module.ecs.cluster_arn
                }

                output "ecs_cluster_name" {
                  description = "ECS cluster name"
                  value       = module.ecs.cluster_name
                }

                output "ecs_service_name" {
                  description = "ECS service name"
                  value       = module.ecs.service_name
                }

                output "database_cluster_endpoint" {
                  description = "Aurora PostgreSQL cluster (writer) endpoint"
                  value       = module.database.cluster_endpoint
                }

                output "database_secret_arn" {
                  description = "Secrets Manager ARN holding the database credentials"
                  value       = module.database.secret_arn
                }

                output "cache_endpoint" {
                  description = "ElastiCache Redis primary endpoint"
                  value       = module.cache.primary_endpoint_address
                }

                output "storage_bucket_name" {
                  description = "S3 bucket name"
                  value       = module.storage.bucket_name
                }

                output "cdn_domain_name" {
                  description = "CloudFront distribution domain name"
                  value       = module.cdn.domain_name
                }

                output "monitoring_dashboard_url" {
                  description = "CloudWatch dashboard URL"
                  value       = module.monitoring.dashboard_url
                }
                """);

        if (recommendedServices.contains("SQS")) {
            outputs.append("""

                    output "queue_url" {
                      description = "SQS queue URL"
                      value       = module.queue.queue_url
                    }
                    """);
        }
        if (recommendedServices.contains("SNS")) {
            outputs.append("""

                    output "notifications_topic_arn" {
                      description = "SNS topic ARN"
                      value       = module.notifications.topic_arn
                    }
                    """);
        }
        if (recommendedServices.contains("EVENTBRIDGE")) {
            outputs.append("""

                    output "event_bus_name" {
                      description = "Custom EventBridge event bus name"
                      value       = module.event_bus.event_bus_name
                    }
                    """);
        }
        if (recommendedServices.contains("STEP_FUNCTIONS")) {
            outputs.append("""

                    output "workflow_state_machine_arn" {
                      description = "Step Functions state machine ARN"
                      value       = module.workflow.state_machine_arn
                    }
                    """);
        }
        if (recommendedServices.contains("DYNAMODB")) {
            outputs.append("""

                    output "nosql_table_name" {
                      description = "DynamoDB table name"
                      value       = module.nosql_table.table_name
                    }
                    """);
        }
        if (recommendedServices.contains("KMS")) {
            outputs.append("""

                    output "encryption_key_arn" {
                      description = "Customer-managed KMS key ARN"
                      value       = module.encryption_key.key_arn
                    }
                    """);
        }
        if (recommendedServices.contains("WAF")) {
            outputs.append("""

                    output "waf_web_acl_arn" {
                      description = "WAF Web ACL ARN"
                      value       = module.waf.web_acl_arn
                    }
                    """);
        }
        if (recommendedServices.contains("LAMBDA")) {
            outputs.append("""

                    output "function_name" {
                      description = "Lambda function name"
                      value       = module.function.function_name
                    }
                    """);
        }

        return outputs.toString();
    }

    private String generateTfvars(Project project, String env) {
        String projectName = project.getName().toLowerCase().replaceAll("[^a-z0-9]", "-");
        boolean isProd = "prod".equals(env);

        return String.format("""
                # Example variable values - copy to terraform.tfvars and adjust for your
                # environment before running terraform init/plan/apply. Contains no
                # secrets: database/cache credentials are generated and stored in AWS
                # Secrets Manager by the aurora-postgresql module, never here.
                project_name    = "%s"
                environment     = "%s"
                aws_region      = "%s"
                vpc_cidr        = "10.0.0.0/16"
                container_port  = 8080
                cpu             = %d
                memory          = %d
                desired_count   = %d
                database_name   = "appdb"

                db_min_capacity_acu = %s
                db_max_capacity_acu = %s
                db_instance_count   = %d

                redis_node_type = "%s"
                redis_num_nodes = %d

                s3_enable_versioning = true

                cloudfront_price_class = "PriceClass_100"
                """,
                projectName, env,
                awsRegion,
                isProd ? 1024 : 512,
                isProd ? 2048 : 1024,
                isProd ? 3 : 1,
                isProd ? "1" : "0.5",
                isProd ? "8" : "2",
                isProd ? 2 : 1,
                isProd ? "cache.t3.small" : "cache.t3.micro",
                isProd ? 2 : 1
        );
    }

    // ---- Resource counting --------------------------------------------------

    private static final Pattern RESOURCE_OR_MODULE_PATTERN =
            Pattern.compile("(?m)^\\s*(resource\\s+\"[^\"]+\"\\s+\"[^\"]+\"|module\\s+\"[^\"]+\")\\s*\\{");

    private int countGeneratedResources(Map<String, String> files) {
        int count = 0;
        for (Map.Entry<String, String> entry : files.entrySet()) {
            if (!entry.getKey().endsWith(".tf")) continue;
            Matcher m = RESOURCE_OR_MODULE_PATTERN.matcher(entry.getValue());
            while (m.find()) count++;
        }
        return count;
    }

    // ---- Static validation (Section 7 of the request) -----------------------
    //
    // No `terraform` binary exists in APMA's runtime container, and running
    // `terraform init`/`validate` would need outbound network access to
    // download the AWS provider inside a live request path - a reliability
    // risk for a core, frequently-used action. This performs genuine,
    // deterministic structural checks in Java instead, and says so plainly.

    private TerraformGenerationResult.ValidationResult validateTerraform(Map<String, String> files) {
        List<TerraformGenerationResult.ValidationCheck> checks = new ArrayList<>();
        boolean allPass = true;

        List<String> unbalanced = new ArrayList<>();
        for (Map.Entry<String, String> entry : files.entrySet()) {
            if (!entry.getKey().endsWith(".tf")) continue;
            String content = entry.getValue();
            long open = content.chars().filter(c -> c == '{').count();
            long close = content.chars().filter(c -> c == '}').count();
            if (open != close) unbalanced.add(entry.getKey());
        }
        if (unbalanced.isEmpty()) {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Brace balance", "PASS", "All generated .tf files have balanced braces."));
        } else {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Brace balance", "FAIL", "Unbalanced braces in: " + String.join(", ", unbalanced)));
            allPass = false;
        }

        boolean hasVersions = files.getOrDefault("versions.tf", "").contains("required_version");
        boolean hasProvider = files.getOrDefault("providers.tf", "").contains("provider \"aws\"");
        if (hasVersions && hasProvider) {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Provider configuration", "PASS",
                    "Terraform version constraint and AWS provider are both declared."));
        } else {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Provider configuration", "FAIL",
                    "Missing required_version (versions.tf) or provider \"aws\" (providers.tf)."));
            allPass = false;
        }

        String allContent = String.join("\n", files.values());
        Set<String> declared = new HashSet<>();
        Matcher declMatcher = Pattern.compile("variable\\s+\"([a-zA-Z_][a-zA-Z0-9_]*)\"")
                .matcher(files.getOrDefault("variables.tf", ""));
        while (declMatcher.find()) declared.add(declMatcher.group(1));

        Set<String> referenced = new TreeSet<>();
        Matcher refMatcher = Pattern.compile("var\\.([a-zA-Z_][a-zA-Z0-9_]*)").matcher(allContent);
        while (refMatcher.find()) referenced.add(refMatcher.group(1));

        Set<String> undeclared = new TreeSet<>(referenced);
        undeclared.removeAll(declared);
        if (undeclared.isEmpty()) {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Variable references", "PASS",
                    referenced.size() + " variable reference(s) all resolve to a declared variable."));
        } else {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Variable references", "FAIL",
                    "Referenced but never declared: " + String.join(", ", undeclared)));
            allPass = false;
        }

        Set<String> addresses = new HashSet<>();
        Set<String> duplicates = new TreeSet<>();
        Matcher resMatcher = Pattern.compile("resource\\s+\"([^\"]+)\"\\s+\"([^\"]+)\"").matcher(allContent);
        while (resMatcher.find()) {
            if (!addresses.add("resource." + resMatcher.group(1) + "." + resMatcher.group(2))) {
                duplicates.add("resource." + resMatcher.group(1) + "." + resMatcher.group(2));
            }
        }
        Matcher modMatcher = Pattern.compile("module\\s+\"([^\"]+)\"\\s*\\{").matcher(allContent);
        while (modMatcher.find()) {
            if (!addresses.add("module." + modMatcher.group(1))) {
                duplicates.add("module." + modMatcher.group(1));
            }
        }
        if (duplicates.isEmpty()) {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Duplicate addresses", "PASS", "No duplicate resource or module addresses."));
        } else {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Duplicate addresses", "FAIL", "Duplicates found: " + String.join(", ", duplicates)));
            allPass = false;
        }

        return new TerraformGenerationResult.ValidationResult(
                allPass ? "PASS" : "FAIL",
                checks,
                "Static validation only - deployment validation must be performed in the customer's AWS environment.");
    }

    // ---- Security review of the generated configuration (Section 8) ---------
    //
    // This scans the root configuration APMA itself generates - the one
    // inline resource (the shared app security group) plus any inline IAM
    // JSON or literal secrets a future change might introduce. It does NOT
    // (and structurally cannot, without also bundling module source into
    // this scan) re-inspect the resource bodies inside the referenced
    // terraform-modules/ catalog, which is why an Informational finding
    // always names that scope boundary explicitly rather than implying a
    // deeper scan happened. That catalog's own encryption/public-access/
    // security-group hardening was independently reviewed this session.

    private List<TerraformGenerationResult.SecurityFinding> scanTerraformSecurity(Map<String, String> files) {
        List<TerraformGenerationResult.SecurityFinding> findings = new ArrayList<>();

        for (Map.Entry<String, String> entry : files.entrySet()) {
            String file = entry.getKey();
            if (!file.endsWith(".tf")) continue;
            String content = entry.getValue();

            Matcher ingressMatcher = Pattern.compile("ingress\\s*\\{([^}]*)\\}", Pattern.DOTALL).matcher(content);
            while (ingressMatcher.find()) {
                if (ingressMatcher.group(1).contains("0.0.0.0/0")) {
                    findings.add(new TerraformGenerationResult.SecurityFinding(
                            file, "aws_security_group (ingress)", "OPEN_INGRESS", "HIGH",
                            "An ingress rule allows access from 0.0.0.0/0 (the entire internet). "
                                    + "Restrict to specific security groups or narrower CIDR ranges."));
                }
            }

            if ((content.contains("\"Action\": \"*\"") || content.contains("\"Action\":\"*\""))
                    && (content.contains("\"Resource\": \"*\"") || content.contains("\"Resource\":\"*\""))) {
                findings.add(new TerraformGenerationResult.SecurityFinding(
                        file, "IAM policy", "EXCESSIVE_IAM_PERMISSIONS", "HIGH",
                        "An IAM policy grants Action \"*\" on Resource \"*\" - scope this to only the "
                                + "actions and resource ARNs actually needed."));
            }

            Matcher secretMatcher = Pattern.compile("(?i)(password|secret)\\s*=\\s*\"([^\"$]{4,})\"").matcher(content);
            while (secretMatcher.find()) {
                String value = secretMatcher.group(2);
                if (!value.isBlank()) {
                    findings.add(new TerraformGenerationResult.SecurityFinding(
                            file, secretMatcher.group(1), "HARDCODED_SECRET", "CRITICAL",
                            "A literal value is assigned to a " + secretMatcher.group(1)
                                    + " argument instead of a variable or Secrets Manager reference."));
                }
            }
        }

        findings.add(new TerraformGenerationResult.SecurityFinding(
                null, null, "SCAN_SCOPE", "INFORMATIONAL",
                "This review covers the root configuration generated above. Resource-level controls "
                        + "(encryption at rest, public-access blocks, security-group restrictions, IAM roles) "
                        + "live in the referenced terraform-modules catalog, which was independently reviewed "
                        + "for this platform and already enforces encryption on Aurora/S3, blocks public S3 "
                        + "access by default, and restricts the database security group to application traffic only."));

        return findings;
    }

    // ---- README generation (Section 11) --------------------------------------

    private String generateReadme(
            Project project, String environment, int resourceCount,
            TerraformGenerationResult.ValidationResult validation,
            List<TerraformGenerationResult.SecurityFinding> securityFindings,
            boolean architectureConsistent, String architectureNote,
            Set<String> recommendedServices) {

        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(project.getName()).append(" - Deployment-Ready Package\n\n");
        sb.append("Environment: `").append(environment).append("` &middot; Target platform: ")
                .append(platformLabel(project.getTargetPlatform())).append(" &middot; Resources: ")
                .append(resourceCount).append("\n\n");

        sb.append("## What this package is\n\n");
        sb.append("APMA prepares everything required for AWS deployment. The customer retains control of "
                + "deployment and executes the generated Infrastructure as Code within their own AWS account. "
                + "APMA does not deploy resources into your AWS account, does not require your AWS deployment "
                + "credentials, and does not run `terraform apply` on your behalf.\n\n");

        sb.append("## Deployment Instructions\n\n");
        sb.append("1. Install Terraform (>= 1.6.0)\n");
        sb.append("2. Configure AWS credentials for your own account (`aws configure`)\n");
        sb.append("3. Review the variables in `terraform.tfvars.example` and copy it to `terraform.tfvars`\n");
        sb.append("4. Initialize Terraform: `terraform init`\n");
        sb.append("5. Validate the configuration: `terraform validate`\n");
        sb.append("6. Review the plan: `terraform plan`\n");
        sb.append("7. Obtain your organization's change-approval sign-off\n");
        sb.append("8. Apply, in your own environment, under your own change-management process: `terraform apply`\n\n");

        sb.append("## Prerequisites\n\n");
        sb.append("- An AWS account you control, with permissions to create VPC, ECS, RDS, S3, CloudFront, "
                + "IAM, and Secrets Manager resources\n");
        sb.append("- AWS Region: `").append(awsRegion).append("` (override via the `aws_region` variable)\n");
        sb.append("- Your own S3 bucket + DynamoDB table for Terraform remote state (see `providers.tf`)\n");
        sb.append("- A container registry push target - this package provisions its own Amazon ECR repository\n");
        sb.append("- Database: Aurora PostgreSQL Serverless v2 (credentials generated and stored in AWS "
                + "Secrets Manager by Terraform - never entered manually)\n");
        sb.append("- Domain/certificate: optional - only required if you front the ALB/CloudFront with a "
                + "custom domain, which is not provisioned automatically\n\n");

        sb.append("## AWS Service Mapping\n\n");
        sb.append("| AWS Service | Role |\n|---|---|\n");
        for (String service : recommendedServices) {
            sb.append("| ").append(titleCase(service)).append(" | ")
                    .append(FIXED_CORE_SERVICES.contains(service) ? "Core (always provisioned)" : "Recommended for this app")
                    .append(" |\n");
        }
        sb.append("\n");

        sb.append("## Architecture Validation\n\n").append(architectureNote).append("\n\n");

        sb.append("## Static Validation\n\n");
        sb.append("Status: **").append(validation.status()).append("**\n\n");
        for (var check : validation.checks()) {
            sb.append("- [").append(check.status()).append("] ").append(check.name())
                    .append(" - ").append(check.message()).append("\n");
        }
        sb.append("\n_").append(validation.disclaimer()).append("_\n\n");

        sb.append("## Security Recommendations\n\n");
        for (var finding : securityFindings) {
            sb.append("- **").append(finding.severity()).append("**");
            if (finding.file() != null) sb.append(" (").append(finding.file()).append(")");
            sb.append(": ").append(finding.message()).append("\n");
        }
        sb.append("\nReview these findings before running `terraform apply`. Add your organization's own "
                + "security tooling (SAST, IaC scanning, policy-as-code) as an additional gate in your own "
                + "deployment pipeline.\n\n");

        sb.append("## Assumptions\n\n");
        sb.append("This package is generated from static repository analysis and AI-assisted reasoning about "
                + "the assessed application. It does not know your production traffic patterns, actual "
                + "infrastructure sizing needs, existing AWS account configuration, or compliance requirements. "
                + "Review and adjust `terraform.tfvars` sizing (CPU/memory/instance counts) before applying.\n\n");

        try {
            Map<String, Object> cost = costEstimationService.estimateCosts(project.getId(), environment);
            @SuppressWarnings("unchecked")
            Map<String, Object> projected = (Map<String, Object>) cost.get("projectedMonthlyCost");
            if (projected != null) {
                sb.append("## Cost Considerations\n\n");
                sb.append("Estimated monthly AWS cost for this configuration: **$")
                        .append(projected.get("total")).append("/month** (region: ").append(awsRegion).append("). "
                                + "See the Cost Estimation page in APMA for the full breakdown and optimization tips.\n\n");
            }
        } catch (Exception e) {
            log.warn("Could not compute cost estimate for README generation on project {}: {}",
                    project.getId(), e.getMessage());
        }

        sb.append("---\n\n_Generated by APMA. This package was not deployed by APMA and APMA never had access "
                + "to your AWS deployment credentials._\n");

        return sb.toString();
    }

    private String titleCase(String token) {
        String[] parts = token.replace("_", " ").toLowerCase().split(" ");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(" ");
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
