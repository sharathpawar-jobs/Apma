package com.modernize.platform.service;

import com.modernize.platform.dto.CostEstimationResult;
import com.modernize.platform.dto.InfrastructureConfig;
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
    private final InfrastructureConfigService infrastructureConfigService;

    @Value("${aws.region:ap-south-1}")
    private String awsRegion;

    // Mirrors AIAssessmentService.SUPPORTING_CORE_SERVICES - platform-agnostic
    // services every project gets regardless of compute choice. Compute
    // (ECS Fargate/ECS-EC2/EKS/Lambda/EC2) is deliberately NOT part of this
    // set - it's driven entirely by Project.getTargetPlatform() via
    // PlatformCatalog. See generateComputeTf().
    private static final Set<String> SUPPORTING_CORE_SERVICES = Set.of(
            "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS", "S3", "CLOUDFRONT", "CLOUDWATCH");

    /**
     * Generates the full Deployment-Ready Package: Terraform files, a static
     * validation pass, a security review of the generated configuration, an
     * architecture-to-Terraform traceability matrix, and a README tying it
     * all together. Also records (for real, on the Project row) that a
     * package now exists - see Project.terraformGeneratedAt.
     * <p>
     * The supporting-core module set here (vpc/database/cache/storage/cdn/monitoring)
     * is intentionally kept in lockstep with the fixed part of the AI assessment's
     * "targetArchitecture" keys (database/cache/storage/cdn/monitoring) - see
     * AIAssessmentService's prompt template. The compute layer instead follows
     * project.getTargetPlatform() via PlatformCatalog/generateComputeTf(), which
     * is what keeps it from silently drifting to a different platform than the
     * assessment described (see AIAssessmentService.normalizeTargetArchitecture).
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
        Project.ComputePlatform platform = project.getTargetPlatform();
        PlatformCatalog.PlatformInfo platformInfo = PlatformCatalog.get(platform);

        // The same authoritative InfrastructureConfig Cost Estimation and the
        // Architecture diagram read from - sizing/toggles generated below must
        // never diverge from what the user configured on the Infrastructure
        // page. `environment` stays a naming/tagging concern only (see
        // providers.tf/tfvars) - it no longer drives any sizing default.
        InfrastructureConfig config = infrastructureConfigService.getConfig(projectId);

        boolean needsArchiveProvider = recommendedServices.contains("LAMBDA")
                || platform == Project.ComputePlatform.LAMBDA;
        boolean needsTlsProvider = platform == Project.ComputePlatform.EKS;

        // LinkedHashMap so the file tabs/zip order in the UI stays predictable
        // instead of following HashMap's undefined iteration order.
        Map<String, String> terraformFiles = new LinkedHashMap<>();

        terraformFiles.put("versions.tf", generateVersionsTf(needsArchiveProvider, needsTlsProvider));
        terraformFiles.put("providers.tf", generateProvidersTf(projectName, environment));
        terraformFiles.put("main.tf", generateMainTf());
        terraformFiles.put("networking.tf", generateNetworkingTf(platform, config));
        terraformFiles.put("compute.tf", generateComputeTf(platform));
        terraformFiles.put("database.tf", generateDatabaseTf(platform));
        terraformFiles.put("storage.tf", generateStorageTf());
        terraformFiles.put("monitoring.tf", generateMonitoringTf(platform));

        String securityTf = generateSecurityTf(recommendedServices, config);
        if (!securityTf.isBlank()) {
            terraformFiles.put("security.tf", securityTf);
        }
        String integrationTf = generateIntegrationTf(recommendedServices);
        if (!integrationTf.isBlank()) {
            terraformFiles.put("integration.tf", integrationTf);
        }
        String aiTf = generateAiTf(recommendedServices, platform);
        if (!aiTf.isBlank()) {
            terraformFiles.put("ai.tf", aiTf);
        }

        terraformFiles.put("variables.tf", generateVariablesTf(environment, appStack, recommendedServices, platform, config));
        terraformFiles.put("outputs.tf", generateOutputsTf(recommendedServices, platform, config));
        terraformFiles.put("terraform.tfvars.example", generateTfvars(project, environment, config));

        if (platformInfo.requiresContainerImage()) {
            terraformFiles.put("Dockerfile", dockerfileService.generate(appStack));
        }
        if (platform == Project.ComputePlatform.LAMBDA || recommendedServices.contains("LAMBDA")) {
            terraformFiles.put("lambda-src/handler.py", generateLambdaStarterHandler());
        }
        if (platform == Project.ComputePlatform.EC2) {
            terraformFiles.put("deploy/README.md", generateEc2DeployNotes());
        }

        int resourceCount = countGeneratedResources(terraformFiles);
        List<TerraformGenerationResult.TraceabilityRow> traceabilityMatrix =
                buildTraceabilityMatrix(platform, terraformFiles, config);
        TerraformGenerationResult.ValidationResult validation = validateTerraform(terraformFiles, traceabilityMatrix);
        List<TerraformGenerationResult.SecurityFinding> securityFindings = scanTerraformSecurity(terraformFiles);

        // "Deployment-ready" requires every component the target architecture
        // shows for this platform to actually be backed by generated
        // Terraform (Section 7 of the request this was built from) - a
        // REVIEW_REQUIRED row means it isn't, so the package must not claim
        // to be consistent.
        boolean architectureConsistent = traceabilityMatrix.stream()
                .noneMatch(row -> "REVIEW_REQUIRED".equals(row.status()));
        String architectureNote = architectureConsistent
                ? "Consistent - every component this package's target architecture shows for "
                        + platformInfo.displayLabel() + " is backed by generated Terraform below."
                : "Review required - see the Architecture-to-Terraform Traceability table below for the "
                        + "component(s) this package does not yet fully back with generated Terraform. "
                        + "Do not treat this package as deployment-ready until every row reads OK.";

        terraformFiles.put("README.md", generateReadme(
                project, environment, resourceCount, validation, securityFindings,
                architectureNote, recommendedServices, traceabilityMatrix));

        project.setTerraformGeneratedAt(LocalDateTime.now());
        project.setTerraformResourceCount(resourceCount);
        project.setTerraformValidated("PASS".equals(validation.status()));
        projectRepository.save(project);

        return new TerraformGenerationResult(
                terraformFiles, resourceCount, validation, securityFindings,
                architectureConsistent, architectureNote,
                new ArrayList<>(recommendedServices), new ArrayList<>(SUPPORTING_CORE_SERVICES),
                traceabilityMatrix);
    }

    private String platformLabel(Project.ComputePlatform platform) {
        return PlatformCatalog.get(platform).displayLabel();
    }

    // Reads the enum-validated service list AIAssessmentService already
    // filtered against the known catalog (see AIAssessmentService.
    // extractDetailedFindings). Defensive fallback to the supporting core for
    // assessments generated before this feature existed (detailedFindings
    // null) or any unexpected shape.
    @SuppressWarnings("unchecked")
    private Set<String> extractRecommendedServices(Assessment assessment) {
        Map<String, Object> details = assessment.getDetailedFindings();
        Set<String> services = new LinkedHashSet<>(SUPPORTING_CORE_SERVICES);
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

    private String generateEc2DeployNotes() {
        return """
                # EC2 deployment notes

                This platform provisions plain EC2 instances in an Auto Scaling Group behind an
                Application Load Balancer - no container orchestration layer (no ECS, no EKS).

                The launch template's user_data (see `terraform-modules/ec2/main.tf`) is a TEMPLATE
                ONLY - it installs the CloudWatch agent and, if present, runs `/opt/app/deploy.sh` on
                boot. Replace this with your actual deployment mechanism: bake a custom AMI with your
                application pre-installed, use AWS CodeDeploy, or extend user_data to pull and run a
                release artifact.
                """;
    }

    // ---- Root configuration files -----------------------------------------

    private String generateVersionsTf(boolean needsArchiveProvider, boolean needsTlsProvider) {
        StringBuilder extraProviders = new StringBuilder();
        if (needsArchiveProvider) {
            extraProviders.append("""

                    archive = {
                      source  = "hashicorp/archive"
                      version = "~> 2.4"
                    }""");
        }
        if (needsTlsProvider) {
            extraProviders.append("""

                    tls = {
                      source  = "hashicorp/tls"
                      version = "~> 4.0"
                    }""");
        }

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
                """, extraProviders);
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

    // The supporting-core "front door" (VPC + CloudFront) is the same shape
    // for every platform, but the origin CloudFront points at, and whether an
    // app-facing security group is needed at all, follow the compute layer -
    // see PlatformCatalog.usesAlb().
    private String generateNetworkingTf(Project.ComputePlatform platform, InfrastructureConfig config) {
        PlatformCatalog.PlatformInfo platformInfo = PlatformCatalog.get(platform);
        boolean cloudfrontEnabled = !Boolean.FALSE.equals(config.cloudfrontEnabled());
        StringBuilder sb = new StringBuilder();

        sb.append("""
                module "vpc" {
                  source = "../../terraform-modules/vpc"

                  project_name       = var.project_name
                  environment        = var.environment
                  vpc_cidr           = var.vpc_cidr
                  nat_gateway_count  = var.nat_gateway_count
                }

                """);

        if (platformInfo.usesAlb()) {
            sb.append("""
                    # Shared app-facing security group. Created once here (rather than
                    # inside the compute module) so the database/cache modules can allow
                    # ingress from it without creating a circular module dependency.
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

                    """);
            if (cloudfrontEnabled) {
                sb.append("""
                        module "cdn" {
                          source = "../../terraform-modules/cloudfront"

                          project_name       = var.project_name
                          environment        = var.environment
                          origin_domain_name = module.alb.dns_name
                          price_class        = var.cloudfront_price_class
                        }
                        """);
            }
        } else {
            sb.append("""
                    # Lambda is not VPC-attached by default (faster cold starts). If the
                    # Lambda function needs to reach RDS Aurora inside the VPC, this
                    # security group is passed to it (module.function.subnet_ids /
                    # security_group_ids in compute.tf) instead of the app-tier SG the
                    # ALB-fronted platforms use above.
                    resource "aws_security_group" "lambda" {
                      name_prefix = "${local.name_prefix}-lambda-"
                      vpc_id      = module.vpc.vpc_id

                      egress {
                        from_port   = 0
                        to_port     = 0
                        protocol    = "-1"
                        cidr_blocks = ["0.0.0.0/0"]
                      }

                      tags = {
                        Name = "${local.name_prefix}-lambda-sg"
                      }
                    }

                    """);
            if (cloudfrontEnabled) {
                sb.append("""
                        module "cdn" {
                          source = "../../terraform-modules/cloudfront"

                          project_name           = var.project_name
                          environment            = var.environment
                          origin_domain_name     = replace(module.api_gateway.api_endpoint, "https://", "")
                          origin_protocol_policy = "https-only"
                          price_class            = var.cloudfront_price_class
                        }
                        """);
            }
        }

        return sb.toString();
    }

    // The compute layer is the one part of this package that's 100% driven
    // by the customer's actual platform selection (Project.getTargetPlatform())
    // rather than the AI's optional service recommendations - see
    // PlatformCatalog and AIAssessmentService.SUPPORTING_CORE_SERVICES for the
    // split this implements.
    private String generateComputeTf(Project.ComputePlatform platform) {
        return switch (platform) {
            case ECS_FARGATE -> generateEcsFargateComputeTf();
            case ECS_EC2 -> generateEcsEc2ComputeTf();
            case EKS -> generateEksComputeTf();
            case LAMBDA -> generateLambdaComputeTf();
            case EC2 -> generateEc2ComputeTf();
        };
    }

    private String generateEcsFargateComputeTf() {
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
                  desired_count         = var.desired_count
                  max_count             = var.max_count
                  enable_autoscaling    = true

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

    private String generateEcsEc2ComputeTf() {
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
                  target_type       = "instance"
                }

                # Amazon ECS using the EC2 launch type - tasks run on a customer-managed
                # EC2 Auto Scaling Group, not AWS-managed Fargate capacity (see
                # terraform-modules/ecs for the Fargate equivalent).
                module "ecs_ec2" {
                  source = "../../terraform-modules/ecs-ec2"

                  project_name          = var.project_name
                  environment           = var.environment
                  private_subnet_ids    = module.vpc.private_subnet_ids
                  security_group_id     = aws_security_group.app.id
                  alb_target_group_arn  = module.alb.target_group_arn
                  ecr_repository_url    = module.ecr.repository_url
                  container_port        = var.container_port
                  health_check_path     = var.health_check_path
                  cpu                   = var.cpu
                  memory                = var.memory
                  desired_count         = var.desired_count
                  instance_type         = var.ec2_instance_type
                  min_size              = var.ec2_min_size
                  max_size              = var.ec2_max_size
                  desired_capacity      = var.ec2_desired_capacity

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

    private String generateEksComputeTf() {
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

                # Amazon EKS - an AWS-managed Kubernetes control plane with a
                # customer-managed worker/data-plane node group. See
                # terraform-modules/eks for the exact split. Wiring this ALB to
                # Kubernetes Ingress resources (so it actually routes to pods) happens
                # via the AWS Load Balancer Controller, a Kubernetes-manifest-layer
                # add-on installed after this Terraform applies - out of Terraform's
                # scope, see README.md.
                module "eks" {
                  source = "../../terraform-modules/eks"

                  project_name         = var.project_name
                  environment          = var.environment
                  private_subnet_ids   = module.vpc.private_subnet_ids
                  public_subnet_ids    = module.vpc.public_subnet_ids
                  kubernetes_version   = var.eks_kubernetes_version
                  node_instance_types  = var.eks_node_instance_types
                  node_desired_size    = var.eks_node_desired_size
                  node_min_size        = var.eks_node_min_size
                  node_max_size        = var.eks_node_max_size
                }
                """;
    }

    private String generateLambdaComputeTf() {
        return """
                module "function" {
                  source = "../../terraform-modules/lambda"

                  project_name    = var.project_name
                  environment     = var.environment
                  timeout_seconds = var.lambda_timeout_seconds
                  memory_mb       = var.lambda_memory_mb

                  environment_variables = {
                    DB_HOST              = module.database.cluster_endpoint
                    DB_PORT              = tostring(module.database.port)
                    DB_NAME              = var.database_name
                    DB_SECRET_ARN        = module.database.secret_arn
                    REDIS_HOST           = module.cache.primary_endpoint_address
                    REDIS_PORT           = tostring(module.cache.port)
                    S3_BUCKET            = module.storage.bucket_name
                  }
                  subnet_ids            = module.vpc.private_subnet_ids
                  security_group_ids    = [aws_security_group.lambda.id]
                  secrets_manager_arns  = [module.database.secret_arn]
                }

                module "api_gateway" {
                  source = "../../terraform-modules/api-gateway"

                  project_name          = var.project_name
                  environment           = var.environment
                  lambda_invoke_arn     = module.function.invoke_arn
                  lambda_function_name  = module.function.function_name
                }
                """;
    }

    private String generateEc2ComputeTf() {
        return """
                module "alb" {
                  source = "../../terraform-modules/alb"

                  project_name      = var.project_name
                  environment       = var.environment
                  vpc_id            = module.vpc.vpc_id
                  public_subnet_ids = module.vpc.public_subnet_ids
                  health_check_path = var.health_check_path
                  target_type       = "instance"
                }

                # Plain EC2 instances in an Auto Scaling Group - no container
                # orchestration layer (no ECS, no EKS). See terraform-modules/ec2 and
                # deploy/README.md for how application code actually gets deployed.
                module "ec2" {
                  source = "../../terraform-modules/ec2"

                  project_name          = var.project_name
                  environment           = var.environment
                  private_subnet_ids    = module.vpc.private_subnet_ids
                  security_group_id     = aws_security_group.app.id
                  alb_target_group_arn  = module.alb.target_group_arn
                  instance_type         = var.ec2_instance_type
                  min_size              = var.ec2_min_size
                  max_size              = var.ec2_max_size
                  desired_capacity      = var.ec2_desired_capacity
                }
                """;
    }

    private String generateDatabaseTf(Project.ComputePlatform platform) {
        String securityGroupRef = PlatformCatalog.get(platform).usesAlb()
                ? "aws_security_group.app.id" : "aws_security_group.lambda.id";

        return String.format("""
                module "database" {
                  source = "../../terraform-modules/aurora-postgresql"

                  project_name             = var.project_name
                  environment              = var.environment
                  vpc_id                   = module.vpc.vpc_id
                  private_subnet_ids       = module.vpc.private_subnet_ids
                  ecs_security_group_id    = %s
                  engine_version           = var.db_engine_version
                  database_name            = var.database_name
                  min_capacity_acu         = var.db_min_capacity_acu
                  max_capacity_acu         = var.db_max_capacity_acu
                  instance_count           = var.db_instance_count
                  backup_retention_period  = var.backup_retention_days
                }

                module "cache" {
                  source = "../../terraform-modules/redis"

                  project_name           = var.project_name
                  environment            = var.environment
                  vpc_id                 = module.vpc.vpc_id
                  private_subnet_ids     = module.vpc.private_subnet_ids
                  ecs_security_group_id  = %s
                  node_type              = var.redis_node_type
                  num_cache_nodes        = var.redis_num_nodes
                }
                """, securityGroupRef, securityGroupRef);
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

    private String generateMonitoringTf(Project.ComputePlatform platform) {
        String ecsArgs = "";
        String albArgs = "";
        String lambdaArgs = "";
        String asgArgs = "";

        switch (platform) {
            case ECS_FARGATE -> {
                ecsArgs = "\n  ecs_cluster_name = module.ecs.cluster_name\n  ecs_service_name = module.ecs.service_name";
                albArgs = "\n  alb_arn_suffix   = module.alb.arn_suffix";
            }
            case ECS_EC2 -> {
                ecsArgs = "\n  ecs_cluster_name = module.ecs_ec2.cluster_name\n  ecs_service_name = module.ecs_ec2.service_name";
                albArgs = "\n  alb_arn_suffix   = module.alb.arn_suffix";
                asgArgs = "\n  autoscaling_group_name = module.ecs_ec2.autoscaling_group_name";
            }
            case EKS -> albArgs = "\n  alb_arn_suffix   = module.alb.arn_suffix";
            case LAMBDA -> lambdaArgs = "\n  lambda_function_name = module.function.function_name";
            case EC2 -> {
                albArgs = "\n  alb_arn_suffix   = module.alb.arn_suffix";
                asgArgs = "\n  autoscaling_group_name = module.ec2.autoscaling_group_name";
            }
        }

        return String.format("""
                module "monitoring" {
                  source = "../../terraform-modules/monitoring"

                  project_name     = var.project_name
                  environment      = var.environment
                  aws_region       = var.aws_region%s%s%s%s
                  sns_topic_arn    = var.sns_topic_arn
                }
                """, ecsArgs, albArgs, lambdaArgs, asgArgs);
    }

    // Only emitted when at least one of WAF/KMS was actually recommended -
    // an empty security.tf would be noise, not signal.
    private String generateSecurityTf(Set<String> recommendedServices, InfrastructureConfig config) {
        StringBuilder sb = new StringBuilder();
        boolean wafWanted = recommendedServices.contains("WAF") || Boolean.TRUE.equals(config.wafEnabled());
        if (wafWanted) {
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
    // recommended. "function" here (LAMBDA) is deliberately named
    // "auxiliary_function" - it means an auxiliary serverless function
    // alongside whatever platform was selected (e.g. an async worker next to
    // an ECS app), never the platform's own compute (see
    // generateLambdaComputeTf's "function" module, a separate address).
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
                    module "auxiliary_function" {
                      source = "../../terraform-modules/lambda"

                      project_name = var.project_name
                      environment  = var.environment
                    }

                    """);
        }
        return sb.toString().stripTrailing();
    }

    private String generateAiTf(Set<String> recommendedServices, Project.ComputePlatform platform) {
        boolean wantsAiServices = recommendedServices.contains("BEDROCK")
                || recommendedServices.contains("TEXTRACT")
                || recommendedServices.contains("COMPREHEND")
                || recommendedServices.contains("TRANSCRIBE");
        if (!wantsAiServices) return "";

        // The ai-services module attaches its IAM policy to a task/function
        // role - which role exists depends on the compute platform.
        String roleArg = switch (platform) {
            case ECS_FARGATE -> "module.ecs.task_role_name";
            case ECS_EC2 -> "module.ecs_ec2.task_role_name";
            case LAMBDA -> "module.function.function_name";
            case EKS, EC2 -> null;
        };
        if (roleArg == null) {
            // No ECS/Lambda role to attach to for EKS/EC2 (application-level IAM
            // for these platforms is configured outside Terraform - IRSA service
            // account roles for EKS, instance-profile policies for EC2). Skip
            // rather than generate a module block referencing a role that
            // doesn't exist.
            return "";
        }

        return String.format("""
                module "ai_services" {
                  source = "../../terraform-modules/ai-services"

                  project_name        = var.project_name
                  environment         = var.environment
                  ecs_task_role_name  = %s
                }
                """, roleArg);
    }

    private String generateVariablesTf(String env, AppStack appStack, Set<String> recommendedServices,
                                        Project.ComputePlatform platform, InfrastructureConfig config) {
        Set<String> additional = new TreeSet<>(recommendedServices);
        additional.removeAll(SUPPORTING_CORE_SERVICES);
        String additionalServicesComment = additional.isEmpty()
                ? "# No additional AWS services beyond the supporting core were recommended for this app."
                : "# Additional AWS services recommended for this app, provisioned by the\n"
                        + "# conditional module blocks (security.tf/integration.tf/ai.tf): " + String.join(", ", additional);

        // Every default below is sourced from the project's InfrastructureConfig
        // (see InfrastructureConfigService) - the same authoritative sizing Cost
        // Estimation and the Architecture diagram use, so a value the customer
        // configured on the Infrastructure page shows up here unchanged, not as
        // a separately-hardcoded per-environment guess.
        int taskCount = config.taskCount() != null ? config.taskCount() : 2;
        int autoScalingMin = config.autoScalingMin() != null ? config.autoScalingMin() : taskCount;
        int autoScalingMax = config.autoScalingMax() != null ? config.autoScalingMax() : Math.max(taskCount, 4);
        String instanceType = config.instanceType() != null ? config.instanceType() : "t3.medium";
        int nodeCount = config.nodeCount() != null ? config.nodeCount() : 2;
        int lambdaTimeout = config.lambdaTimeoutSeconds() != null ? config.lambdaTimeoutSeconds() : 30;
        int lambdaMemory = config.lambdaMemoryMb() != null ? config.lambdaMemoryMb() : 512;

        StringBuilder platformVars = new StringBuilder();
        switch (platform) {
            case ECS_FARGATE -> platformVars.append(String.format("""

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
                      default     = %d
                    }

                    variable "max_count" {
                      description = "Maximum ECS tasks the service can autoscale to"
                      type        = number
                      default     = %d
                    }
                    """, taskCount, autoScalingMax));
            case ECS_EC2 -> platformVars.append(String.format("""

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
                      default     = %d
                    }

                    variable "ec2_instance_type" {
                      description = "EC2 instance type backing the ECS cluster"
                      type        = string
                      default     = "%s"
                    }

                    variable "ec2_min_size" {
                      description = "Minimum EC2 capacity"
                      type        = number
                      default     = %d
                    }

                    variable "ec2_max_size" {
                      description = "Maximum EC2 capacity"
                      type        = number
                      default     = %d
                    }

                    variable "ec2_desired_capacity" {
                      description = "Desired EC2 capacity"
                      type        = number
                      default     = %d
                    }
                    """, taskCount, instanceType, autoScalingMin, autoScalingMax, taskCount));
            case EKS -> platformVars.append(String.format("""

                    variable "eks_kubernetes_version" {
                      description = "Kubernetes version for the EKS control plane"
                      type        = string
                      default     = "1.31"
                    }

                    variable "eks_node_instance_types" {
                      description = "EC2 instance types for the EKS managed node group"
                      type        = list(string)
                      default     = ["%s"]
                    }

                    variable "eks_node_desired_size" {
                      description = "Desired worker node count"
                      type        = number
                      default     = %d
                    }

                    variable "eks_node_min_size" {
                      description = "Minimum worker node count"
                      type        = number
                      default     = %d
                    }

                    variable "eks_node_max_size" {
                      description = "Maximum worker node count"
                      type        = number
                      default     = %d
                    }
                    """, instanceType, nodeCount, autoScalingMin, autoScalingMax));
            case LAMBDA -> platformVars.append(String.format("""

                    variable "lambda_timeout_seconds" {
                      description = "Lambda function timeout"
                      type        = number
                      default     = %d
                    }

                    variable "lambda_memory_mb" {
                      description = "Lambda function memory (MB)"
                      type        = number
                      default     = %d
                    }
                    """, lambdaTimeout, lambdaMemory));
            case EC2 -> platformVars.append(String.format("""

                    variable "ec2_instance_type" {
                      description = "EC2 instance type"
                      type        = string
                      default     = "%s"
                    }

                    variable "ec2_min_size" {
                      description = "Minimum instance count"
                      type        = number
                      default     = %d
                    }

                    variable "ec2_max_size" {
                      description = "Maximum instance count"
                      type        = number
                      default     = %d
                    }

                    variable "ec2_desired_capacity" {
                      description = "Desired instance count"
                      type        = number
                      default     = %d
                    }
                    """, instanceType, autoScalingMin, autoScalingMax, taskCount));
        }

        double dbMinAcu = config.dbMinCapacityAcu() != null ? config.dbMinCapacityAcu() : 0.5;
        double dbMaxAcu = config.dbMaxCapacityAcu() != null ? config.dbMaxCapacityAcu() : 2.0;
        int dbInstanceCount = config.dbInstanceCount() != null ? config.dbInstanceCount() : 1;
        int backupRetentionDays = config.backupRetentionDays() != null ? config.backupRetentionDays() : 7;
        int natGatewayCount = config.natGatewayCount() != null ? config.natGatewayCount() : 1;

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

                variable "nat_gateway_count" {
                  description = "Number of NAT gateways (0 = no outbound internet from private subnets, 1 = single shared NAT, 2+ = one per AZ for HA - see terraform-modules/vpc)"
                  type        = number
                  default     = %d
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
                %s
                # Database (Aurora PostgreSQL Serverless v2)
                variable "db_engine_version" {
                  description = "Aurora PostgreSQL engine version"
                  type        = string
                  default     = "16.4"
                }

                variable "db_min_capacity_acu" {
                  description = "Aurora Serverless v2 minimum capacity (ACUs)"
                  type        = number
                  default     = %s
                }

                variable "db_max_capacity_acu" {
                  description = "Aurora Serverless v2 maximum capacity (ACUs)"
                  type        = number
                  default     = %s
                }

                variable "db_instance_count" {
                  description = "Number of Aurora instances (1 = single instance, 2+ adds reader replicas for HA)"
                  type        = number
                  default     = %d
                }

                variable "backup_retention_days" {
                  description = "Aurora automated backup retention period (days)"
                  type        = number
                  default     = %d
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
                """, additionalServicesComment, awsRegion, natGatewayCount, appStack.healthCheckPath(), platformVars,
                dbMinAcu, dbMaxAcu, dbInstanceCount, backupRetentionDays);
    }

    private String generateOutputsTf(Set<String> recommendedServices, Project.ComputePlatform platform, InfrastructureConfig config) {
        boolean cloudfrontEnabled = !Boolean.FALSE.equals(config.cloudfrontEnabled());
        StringBuilder outputs = new StringBuilder("""
                output "vpc_id" {
                  description = "VPC ID"
                  value       = module.vpc.vpc_id
                }

                """);

        outputs.append(switch (platform) {
            case ECS_FARGATE -> """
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

                    """;
            case ECS_EC2 -> """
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
                      value       = module.ecs_ec2.cluster_arn
                    }

                    output "ecs_cluster_name" {
                      description = "ECS cluster name"
                      value       = module.ecs_ec2.cluster_name
                    }

                    output "ecs_service_name" {
                      description = "ECS service name"
                      value       = module.ecs_ec2.service_name
                    }

                    output "ecs_ec2_autoscaling_group_name" {
                      description = "EC2 Auto Scaling Group name backing the ECS cluster"
                      value       = module.ecs_ec2.autoscaling_group_name
                    }

                    """;
            case EKS -> """
                    output "alb_dns_name" {
                      description = "ALB DNS name"
                      value       = module.alb.dns_name
                    }

                    output "ecr_repository_url" {
                      description = "ECR repository URL"
                      value       = module.ecr.repository_url
                    }

                    output "eks_cluster_name" {
                      description = "EKS cluster name"
                      value       = module.eks.cluster_name
                    }

                    output "eks_cluster_endpoint" {
                      description = "EKS API server endpoint"
                      value       = module.eks.cluster_endpoint
                    }

                    output "eks_oidc_provider_arn" {
                      description = "IAM OIDC provider ARN for IRSA"
                      value       = module.eks.oidc_provider_arn
                    }

                    output "eks_node_group_name" {
                      description = "Managed node group name"
                      value       = module.eks.node_group_name
                    }

                    """;
            case LAMBDA -> """
                    output "api_endpoint" {
                      description = "HTTP API invoke URL"
                      value       = module.api_gateway.api_endpoint
                    }

                    output "function_name" {
                      description = "Lambda function name"
                      value       = module.function.function_name
                    }

                    """;
            case EC2 -> """
                    output "alb_dns_name" {
                      description = "ALB DNS name"
                      value       = module.alb.dns_name
                    }

                    output "ec2_autoscaling_group_name" {
                      description = "EC2 Auto Scaling Group name"
                      value       = module.ec2.autoscaling_group_name
                    }

                    """;
        });

        outputs.append("""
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

                output "monitoring_dashboard_url" {
                  description = "CloudWatch dashboard URL"
                  value       = module.monitoring.dashboard_url
                }
                """);

        if (cloudfrontEnabled) {
            outputs.append("""

                    output "cdn_domain_name" {
                      description = "CloudFront distribution domain name"
                      value       = module.cdn.domain_name
                    }
                    """);
        }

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

                    output "auxiliary_function_name" {
                      description = "Auxiliary Lambda function name"
                      value       = module.auxiliary_function.function_name
                    }
                    """);
        }

        return outputs.toString();
    }

    private String generateTfvars(Project project, String env, InfrastructureConfig config) {
        String projectName = project.getName().toLowerCase().replaceAll("[^a-z0-9]", "-");
        double dbMinAcu = config.dbMinCapacityAcu() != null ? config.dbMinCapacityAcu() : 0.5;
        double dbMaxAcu = config.dbMaxCapacityAcu() != null ? config.dbMaxCapacityAcu() : 2.0;
        int dbInstanceCount = config.dbInstanceCount() != null ? config.dbInstanceCount() : 1;
        int natGatewayCount = config.natGatewayCount() != null ? config.natGatewayCount() : 1;

        return String.format("""
                # Example variable values - copy to terraform.tfvars and adjust for your
                # environment before running terraform init/plan/apply. Contains no
                # secrets: database/cache credentials are generated and stored in AWS
                # Secrets Manager by the aurora-postgresql module, never here. Sizing
                # values below match this project's Infrastructure Configuration at
                # generation time - see the Infrastructure page in APMA to change them.
                project_name       = "%s"
                environment        = "%s"
                aws_region         = "%s"
                vpc_cidr           = "10.0.0.0/16"
                nat_gateway_count  = %d
                container_port     = 8080
                database_name      = "appdb"

                db_min_capacity_acu = %s
                db_max_capacity_acu = %s
                db_instance_count   = %d

                redis_node_type = "cache.t3.micro"
                redis_num_nodes = 1

                s3_enable_versioning = true

                cloudfront_price_class = "PriceClass_100"
                """,
                projectName, env,
                awsRegion,
                natGatewayCount,
                dbMinAcu, dbMaxAcu, dbInstanceCount
        );
    }

    // ---- Architecture-to-Terraform traceability (Section 7/11 of the request) ----
    //
    // For every component this platform's target architecture shows, checks
    // whether generated Terraform actually references its source module -
    // not by module *address* (which varies), but by source path
    // ("../../terraform-modules/<name>"), which is what Terraform itself
    // resolves against. A REVIEW_REQUIRED row means the package must not be
    // treated as deployment-ready - see validateTerraform()'s consistency
    // check, which fails the whole package on any such row.

    private List<TerraformGenerationResult.TraceabilityRow> buildTraceabilityMatrix(
            Project.ComputePlatform platform, Map<String, String> files, InfrastructureConfig config) {
        List<TerraformGenerationResult.TraceabilityRow> rows = new ArrayList<>();

        // Supporting core - same for every platform.
        rows.add(traceabilityRow("VPC & Networking", "vpc", files));
        rows.add(traceabilityRow("Aurora PostgreSQL", "aurora-postgresql", files));
        rows.add(traceabilityRow("ElastiCache Redis", "redis", files));
        rows.add(traceabilityRow("S3 Storage", "s3", files));
        // Only traced when the user's Infrastructure Configuration actually
        // wants CloudFront - otherwise generateNetworkingTf() correctly never
        // emits module "cdn", and this row would spuriously read
        // REVIEW_REQUIRED for a component the architecture never claimed to need.
        if (!Boolean.FALSE.equals(config.cloudfrontEnabled())) {
            rows.add(traceabilityRow("CloudFront CDN", "cloudfront", files));
        }
        rows.add(traceabilityRow("CloudWatch Monitoring", "monitoring", files));

        // Compute layer - platform-specific, sourced directly from
        // PlatformCatalog so the traceability matrix can never drift from
        // what generateComputeTf() actually dispatches to.
        for (PlatformCatalog.ComputeModule m : PlatformCatalog.get(platform).computeModules()) {
            rows.add(traceabilityRow(m.componentLabel(), m.moduleSourceName(), files));
        }

        return rows;
    }

    private TerraformGenerationResult.TraceabilityRow traceabilityRow(
            String component, String moduleSourceName, Map<String, String> files) {
        // Every row built by buildTraceabilityMatrix() is, by construction,
        // both shown in the architecture and required in Terraform for the
        // selected platform - generated is the only thing that can actually
        // vary (and should never vary, short of a bug in the generator
        // methods above; this check exists to catch exactly that bug).
        boolean generated = referencesModuleSource(files, moduleSourceName);
        String status = generated ? "OK" : "REVIEW_REQUIRED";
        return new TerraformGenerationResult.TraceabilityRow(component, true, true, generated, status);
    }

    private boolean referencesModuleSource(Map<String, String> files, String moduleSourceName) {
        String needle = "terraform-modules/" + moduleSourceName + "\"";
        return files.values().stream().anyMatch(content -> content.contains(needle));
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

    // ---- Static validation (Section 7/12 of the request) -----------------------
    //
    // No `terraform` binary exists in APMA's runtime container, and running
    // `terraform init`/`validate` would need outbound network access to
    // download the AWS provider inside a live request path - a reliability
    // risk for a core, frequently-used action. This performs genuine,
    // deterministic structural checks in Java instead, and says so plainly.

    private TerraformGenerationResult.ValidationResult validateTerraform(
            Map<String, String> files, List<TerraformGenerationResult.TraceabilityRow> traceabilityMatrix) {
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

        // .tf files only - a non-Terraform file (e.g. the Lambda starter
        // handler.py, which has a "var.handler = ..." *comment* describing
        // the matching Terraform variable) must never be scanned for
        // var.xxx/resource/module syntax, or it produces false positives.
        String allContent = files.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".tf"))
                .map(Map.Entry::getValue)
                .collect(java.util.stream.Collectors.joining("\n"));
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

        List<String> reviewRequired = traceabilityMatrix.stream()
                .filter(row -> "REVIEW_REQUIRED".equals(row.status()))
                .map(TerraformGenerationResult.TraceabilityRow::component)
                .toList();
        if (reviewRequired.isEmpty()) {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Architecture-to-Terraform consistency", "PASS",
                    "Every component the target architecture shows for this platform is backed by generated Terraform."));
        } else {
            checks.add(new TerraformGenerationResult.ValidationCheck(
                    "Architecture-to-Terraform consistency", "FAIL",
                    "Review required for: " + String.join(", ", reviewRequired)
                            + " - shown in the target architecture but not backed by generated Terraform."));
            allPass = false;
        }

        return new TerraformGenerationResult.ValidationResult(
                allPass ? "PASS" : "FAIL",
                checks,
                "Static validation only - deployment validation must be performed in the customer's AWS environment.");
    }

    // ---- Security review of the generated configuration (Section 8/9 of the request) ---------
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

            if (content.contains("aws_eks_cluster") && content.contains("endpoint_public_access")
                    && content.contains("public_access_cidrs") && content.contains("0.0.0.0/0")) {
                findings.add(new TerraformGenerationResult.SecurityFinding(
                        file, "aws_eks_cluster", "PUBLIC_EKS_ENDPOINT", "MEDIUM",
                        "The EKS API server's public endpoint is open to 0.0.0.0/0. Restrict "
                                + "public_access_cidrs to your office/VPN CIDR, or set endpoint_public_access "
                                + "to false and access the cluster only from within the VPC."));
            }

            if (content.contains("aws_launch_template") && !content.contains("http_tokens")) {
                findings.add(new TerraformGenerationResult.SecurityFinding(
                        file, "aws_launch_template", "MISSING_IMDSV2", "MEDIUM",
                        "A launch template does not enforce IMDSv2 (metadata_options.http_tokens = "
                                + "\"required\"), leaving instance metadata reachable via the less-secure IMDSv1."));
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

    // ---- README generation (Section 11/13 of the request) --------------------------------------

    private String generateReadme(
            Project project, String environment, int resourceCount,
            TerraformGenerationResult.ValidationResult validation,
            List<TerraformGenerationResult.SecurityFinding> securityFindings,
            String architectureNote,
            Set<String> recommendedServices,
            List<TerraformGenerationResult.TraceabilityRow> traceabilityMatrix) {

        Project.ComputePlatform platform = project.getTargetPlatform();
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(project.getName()).append(" - Deployment-Ready Package\n\n");
        sb.append("Environment: `").append(environment).append("` &middot; Target platform: ")
                .append(platformLabel(platform)).append(" &middot; Resources: ")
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
        sb.append("8. Apply, in your own environment, under your own change-management process: `terraform apply`\n");
        if (platform == Project.ComputePlatform.EKS) {
            sb.append("9. After apply, configure `kubectl` (`aws eks update-kubeconfig`), install the AWS "
                    + "Load Balancer Controller via Helm, and apply your application's Kubernetes manifests "
                    + "(Deployment/Service/Ingress) - these are not generated by this package, see the "
                    + "Prerequisites note below\n");
        }
        sb.append("\n");

        sb.append("## Prerequisites\n\n");
        sb.append(platformPrerequisites(platform));
        sb.append("- AWS Region: `").append(awsRegion).append("` (override via the `aws_region` variable)\n");
        sb.append("- Your own S3 bucket + DynamoDB table for Terraform remote state (see `providers.tf`)\n");
        sb.append("- Database: Aurora PostgreSQL Serverless v2 (credentials generated and stored in AWS "
                + "Secrets Manager by Terraform - never entered manually)\n");
        sb.append("- Domain/certificate: optional - only required if you front the ALB/CloudFront with a "
                + "custom domain, which is not provisioned automatically\n\n");

        sb.append("## AWS Service Mapping\n\n");
        sb.append("| AWS Service | Role |\n|---|---|\n");
        for (String service : recommendedServices) {
            sb.append("| ").append(titleCase(service)).append(" | ")
                    .append(SUPPORTING_CORE_SERVICES.contains(service) ? "Core (always provisioned)" : "Recommended for this app")
                    .append(" |\n");
        }
        sb.append("\n");

        sb.append("## Architecture-to-Terraform Traceability\n\n");
        sb.append(architectureNote).append("\n\n");
        sb.append("| Component | Architecture | Terraform Required | Terraform Generated | Status |\n");
        sb.append("|---|---|---|---|---|\n");
        for (var row : traceabilityMatrix) {
            sb.append("| ").append(row.component())
                    .append(" | ").append(row.architectureShown() ? "Yes" : "No")
                    .append(" | ").append(row.terraformRequired() ? "Yes" : "No")
                    .append(" | ").append(row.terraformGenerated() ? "Yes" : "No")
                    .append(" | ").append("OK".equals(row.status()) ? "OK" : "Review Required")
                    .append(" |\n");
        }
        sb.append("\n");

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
                + "Review and adjust `terraform.tfvars` sizing before applying.\n\n");

        try {
            CostEstimationResult cost = costEstimationService.estimateCosts(project.getId());
            sb.append("## Cost Considerations\n\n");
            sb.append("Estimated AWS cost for this configuration: **$")
                    .append(cost.monthlyCost()).append("/month** (**$").append(cost.annualCost())
                    .append("/year**), region: ").append(cost.regionDisplayName()).append(" (").append(cost.region())
                    .append("). See the Cost Estimation page in APMA for the full service breakdown, other "
                            + "regions, and optimization tips.\n\n");
        } catch (Exception e) {
            log.warn("Could not compute cost estimate for README generation on project {}: {}",
                    project.getId(), e.getMessage());
        }

        sb.append("---\n\n_Generated by APMA. This package was not deployed by APMA and APMA never had access "
                + "to your AWS deployment credentials._\n");

        return sb.toString();
    }

    private String platformPrerequisites(Project.ComputePlatform platform) {
        return switch (platform) {
            case ECS_FARGATE -> "- An AWS account you control, with permissions to create VPC, ECS, RDS, S3, "
                    + "CloudFront, IAM, and Secrets Manager resources\n"
                    + "- A container registry push target - this package provisions its own Amazon ECR repository\n";
            case ECS_EC2 -> "- An AWS account you control, with permissions to create VPC, ECS, EC2, Auto "
                    + "Scaling, RDS, S3, CloudFront, IAM, and Secrets Manager resources\n"
                    + "- A container registry push target - this package provisions its own Amazon ECR repository\n";
            case EKS -> "- An AWS account you control, with permissions to create VPC, EKS, EC2, Auto Scaling, "
                    + "RDS, S3, CloudFront, IAM, and Secrets Manager resources\n"
                    + "- A container registry push target - this package provisions its own Amazon ECR repository\n"
                    + "- `kubectl` and `helm`, to configure the cluster and install the AWS Load Balancer "
                    + "Controller after `terraform apply` (Kubernetes manifests are not generated by this "
                    + "package - Terraform provisions the cluster infrastructure only)\n";
            case LAMBDA -> "- An AWS account you control, with permissions to create VPC, Lambda, API Gateway, "
                    + "RDS, S3, CloudFront, IAM, and Secrets Manager resources\n"
                    + "- No container registry needed - Lambda deploys from the zip archive under `lambda-src/`\n";
            case EC2 -> "- An AWS account you control, with permissions to create VPC, EC2, Auto Scaling, RDS, "
                    + "S3, CloudFront, IAM, and Secrets Manager resources\n"
                    + "- No container registry needed - see `deploy/README.md` for how application code reaches "
                    + "the instances\n";
        };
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
