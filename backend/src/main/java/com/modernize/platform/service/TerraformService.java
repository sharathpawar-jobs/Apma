package com.modernize.platform.service;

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

import java.util.*;

import org.springframework.beans.factory.annotation.Value;

@Service
@RequiredArgsConstructor
@Slf4j
public class TerraformService {

    private final ProjectRepository projectRepository;
    private final AssessmentRepository assessmentRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final AppStackDetector appStackDetector;
    private final DockerfileService dockerfileService;

    @Value("${aws.region:ap-south-1}")
    private String awsRegion;

    // Mirrors AIAssessmentService.FIXED_CORE_SERVICES - always provisioned
    // regardless of what the assessment recommends.
    private static final Set<String> FIXED_CORE_SERVICES = Set.of(
            "VPC", "ALB", "ECS_FARGATE", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
            "S3", "CLOUDFRONT", "CLOUDWATCH");

    /**
     * Generate Terraform configuration based on the assessment results.
     * <p>
     * The module set here (vpc/ecr/alb/ecs/database/cache/storage/cdn/monitoring)
     * is intentionally kept in lockstep with the "targetArchitecture" keys the AI
     * assessment produces (compute/database/cache/storage/cdn/monitoring) - see
     * AIAssessmentService's prompt template. If that template changes, this needs
     * to change with it, or the generated infrastructure stops matching what the
     * assessment told the user they'd get.
     */
    public Map<String, String> generateTerraform(UUID projectId, String environment) {
        log.info("Generating Terraform for project {} in env {}", projectId, environment);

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

        // LinkedHashMap so the file tabs/zip order in the UI stays predictable
        // (main.tf first) instead of following HashMap's undefined iteration order.
        Map<String, String> terraformFiles = new LinkedHashMap<>();

        terraformFiles.put("main.tf", generateMainTf(project, assessment, environment, recommendedServices));
        terraformFiles.put("Dockerfile", dockerfileService.generate(appStack));
        terraformFiles.put("variables.tf", generateVariablesTf(project, environment, appStack, recommendedServices));
        terraformFiles.put("outputs.tf", generateOutputsTf(recommendedServices));
        terraformFiles.put("terraform.tfvars", generateTfvars(project, environment));
        if (recommendedServices.contains("LAMBDA")) {
            terraformFiles.put("lambda-src/handler.py", generateLambdaStarterHandler());
        }

        return terraformFiles;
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

    private String generateMainTf(Project project, Assessment assessment, String env, Set<String> recommendedServices) {
        String projectName = project.getName().toLowerCase().replaceAll("[^a-z0-9]", "-");
        boolean needsArchiveProvider = recommendedServices.contains("LAMBDA");

        String archiveProviderBlock = needsArchiveProvider ? """

                    archive = {
                      source  = "hashicorp/archive"
                      version = "~> 2.4"
                    }""" : "";

        String header = String.format("""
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
                  # CUSTOMIZE THIS: create your own S3 bucket + DynamoDB lock table
                  # first (see the migration guide's "Create Your Own Terraform
                  # Backend" step), then replace the bucket name below - or run
                  # `terraform init -backend-config="bucket=YOUR_BUCKET_NAME"`
                  # instead of editing this file. This can NOT be your own AWS
                  # account's default state bucket from another project, and it
                  # is never the platform's own bucket - every downloaded bundle
                  # needs its own.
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

                module "vpc" {
                  source = "../../terraform-modules/vpc"

                  project_name = var.project_name
                  environment  = var.environment
                  vpc_cidr     = var.vpc_cidr
                }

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

                # Shared app security group. Created once here (rather than inside the
                # ecs module) so the database/cache modules can allow ingress from it
                # without creating a circular module dependency with ecs (which in turn
                # needs the database's secret ARN to wire up credentials).
                resource "aws_security_group" "app" {
                  name_prefix = "${var.project_name}-app-"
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
                    Name = "${var.project_name}-${var.environment}-app-sg"
                  }
                }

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

                module "storage" {
                  source = "../../terraform-modules/s3"

                  project_name      = var.project_name
                  environment       = var.environment
                  enable_versioning = var.s3_enable_versioning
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

                module "cdn" {
                  source = "../../terraform-modules/cloudfront"

                  project_name = var.project_name
                  environment  = var.environment
                  alb_dns_name = module.alb.dns_name
                  price_class  = var.cloudfront_price_class
                }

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
                """, archiveProviderBlock, projectName, env);

        return header + generateConditionalModules(recommendedServices);
    }

    // Appends a module block for each additionally-recommended service beyond
    // the fixed core, selected from a known, pre-built catalog - the AI never
    // generates Terraform itself, it only selects which of these modules
    // apply (see AIAssessmentService.KNOWN_AWS_SERVICES). Anything outside
    // that catalog was already dropped during assessment parsing, so this
    // switch only ever sees recognized keys; the default case is defensive.
    private String generateConditionalModules(Set<String> recommendedServices) {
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

        if (recommendedServices.contains("KMS")) {
            sb.append("""

                    module "encryption_key" {
                      source = "../../terraform-modules/kms"

                      project_name = var.project_name
                      environment  = var.environment
                    }
                    """);
        }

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

        if (recommendedServices.contains("LAMBDA")) {
            sb.append("""

                    module "function" {
                      source = "../../terraform-modules/lambda"

                      project_name = var.project_name
                      environment  = var.environment
                    }
                    """);
        }

        boolean wantsAiServices = recommendedServices.contains("BEDROCK")
                || recommendedServices.contains("TEXTRACT")
                || recommendedServices.contains("COMPREHEND")
                || recommendedServices.contains("TRANSCRIBE");
        if (wantsAiServices) {
            sb.append("""

                    module "ai_services" {
                      source = "../../terraform-modules/ai-services"

                      project_name        = var.project_name
                      environment         = var.environment
                      ecs_task_role_name  = module.ecs.task_role_name
                    }
                    """);
        }

        return sb.toString();
    }

    private String generateVariablesTf(Project project, String env, AppStack appStack, Set<String> recommendedServices) {
        Set<String> additional = new TreeSet<>(recommendedServices);
        additional.removeAll(FIXED_CORE_SERVICES);
        String additionalServicesComment = additional.isEmpty()
                ? "# No additional AWS services beyond the fixed core were recommended for this app."
                : "# Additional AWS services recommended for this app, provisioned by the\n"
                        + "# conditional module blocks in main.tf: " + String.join(", ", additional);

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
                  description = "Environment (dev, staging, prod)"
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
}
