
package com.modernize.platform.service;

import com.modernize.platform.dto.CostEstimationRequest;
import com.modernize.platform.dto.CostEstimationResult;
import com.modernize.platform.dto.InfrastructureConfig;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Assessment;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

// Estimates the AWS cost of a project's actual target architecture -
// platform-driven (via PlatformCatalog, the same catalog TerraformService's
// compute dispatcher uses), region-aware (via RegionPricingCatalog), and
// sized from the project's persisted InfrastructureConfig (see
// InfrastructureConfigService) - the same authoritative record Target
// Architecture and Terraform Generation read from, so all three can never
// diverge. Deliberately answers only "what will this cost on AWS" - it does
// NOT attempt to estimate or compare against current/on-premise/legacy cost
// (P1-adjacent fix; that concept was previously fabricated with no real
// user input and has been removed entirely, see CostEstimationResult).
@Service
@RequiredArgsConstructor
@Slf4j
public class CostEstimationService {

    private final AssessmentRepository assessmentRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final ProjectRepository projectRepository;
    private final AppStackDetector appStackDetector;
    private final InfrastructureConfigService infrastructureConfigService;

    // Base AWS pricing (approximate USD/month, ap-south-1 baseline - i.e.
    // RegionPricingCatalog's ap-south-1 multiplier is 1.00 so these are the
    // literal numbers used for the default region, scaled by multiplier for
    // every other region).
    private static final Map<String, Double> ECS_PRICING = Map.of(
            "512_1024", 18.79,
            "1024_2048", 37.58,
            "2048_4096", 75.17,
            "4096_8192", 150.34
    );

    // Aurora PostgreSQL Serverless v2 - the only database module APMA
    // generates (terraform-modules/aurora-postgresql). Priced by ACU-hour,
    // not a fixed instance-class table, so this number can never diverge
    // from what Terraform actually provisions (min/max capacity, instance
    // count) - see InfrastructureConfig's class comment for why there is no
    // "instance class" concept anywhere in this platform.
    private static final double AURORA_ACU_HOURLY = 0.12;

    private static final double REDIS_FLAT_MONTHLY = 24.82; // cache.t3.small-equivalent flat baseline

    private static final Map<String, Double> EC2_INSTANCE_PRICING = Map.of(
            "t3.small", 15.18,
            "t3.medium", 30.37,
            "t3.large", 60.74,
            "m5.large", 70.08,
            "m5.xlarge", 140.16
    );

    private static final double ALB_BASE_COST = 22.27;
    private static final double ALB_LCU_COST = 5.84;
    private static final double S3_STORAGE_PER_GB = 0.025;
    private static final double ECR_STORAGE_PER_GB = 0.10;
    private static final double CLOUDWATCH_BASE = 10.00;
    private static final double NAT_GATEWAY_COST = 32.40;
    private static final double DATA_TRANSFER_PER_GB = 0.109;
    private static final int DATA_TRANSFER_BASELINE_GB = 100;
    private static final double CLOUDFRONT_BASE = 15.00;
    private static final double EKS_CLUSTER_HOURLY = 0.10;
    private static final double API_GATEWAY_PER_MILLION_REQUESTS = 1.00;
    private static final double LAMBDA_PRICE_PER_MILLION_REQUESTS = 0.20;
    private static final double LAMBDA_PRICE_PER_GB_SECOND = 0.0000166667;
    private static final double LAMBDA_DEFAULT_AVG_DURATION_MS = 200;

    // Platform-agnostic supporting services every project gets, priced
    // directly below rather than through the generic optional-service loop -
    // mirrors AIAssessmentService.SUPPORTING_CORE_SERVICES /
    // TerraformService.SUPPORTING_CORE_SERVICES.
    private static final Set<String> SUPPORTING_CORE_SERVICES = Set.of(
            "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS", "S3", "CLOUDFRONT", "CLOUDWATCH");

    // Flat, clearly-caveated monthly baselines for optional AI-recommended
    // services beyond the supporting core - genuinely usage-based services
    // (SQS, EventBridge, Bedrock, etc.) get a light-usage estimate here
    // rather than a workload-specific formula, since APMA has no real
    // traffic data for a not-yet-deployed application.
    private static final Map<String, Double> OPTIONAL_SERVICE_BASE_COST = Map.ofEntries(
            Map.entry("SQS", 0.40),
            Map.entry("SNS", 0.50),
            Map.entry("DYNAMODB", 5.00),
            Map.entry("WAF", 6.00),
            Map.entry("KMS", 1.00),
            Map.entry("EVENTBRIDGE", 1.00),
            Map.entry("STEP_FUNCTIONS", 2.50),
            Map.entry("BEDROCK", 10.00),
            Map.entry("TEXTRACT", 5.00),
            Map.entry("COMPREHEND", 5.00),
            Map.entry("TRANSCRIBE", 5.00),
            Map.entry("LAMBDA", 5.00)
    );

    public CostEstimationResult estimateCosts(UUID projectId) {
        return estimateCosts(projectId, CostEstimationRequest.none());
    }

    public CostEstimationResult estimateCosts(UUID projectId, CostEstimationRequest overrides) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
        Assessment assessment = assessmentRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment for project", projectId));

        InfrastructureConfig config = infrastructureConfigService.getConfig(projectId).withOverrides(overrides);
        log.info("Estimating AWS cost for project {} from InfrastructureConfig (region={})", projectId, config.region());

        RegionPricingCatalog.RegionInfo regionInfo = RegionPricingCatalog.get(config.region());
        double mult = regionInfo.priceMultiplier();

        Project.ComputePlatform platform = project.getTargetPlatform();
        PlatformCatalog.PlatformInfo platformInfo = PlatformCatalog.get(platform);

        List<CostEstimationResult.CostLineItem> items = new ArrayList<>();

        switch (platform) {
            case ECS_FARGATE -> addEcsFargateCost(items, config, mult);
            case ECS_EC2 -> addEcsEc2Cost(items, config, mult);
            case EKS -> addEksCost(items, config, mult);
            case LAMBDA -> addLambdaCost(items, config, mult);
            case EC2 -> addEc2Cost(items, config, mult);
        }

        if (platformInfo.usesAlb()) {
            double albCost = (ALB_BASE_COST + ALB_LCU_COST) * mult;
            items.add(lineItem("Application Load Balancer", "HTTP/HTTPS ingress", "1", albCost));
        }

        if (platformInfo.requiresContainerImage()) {
            double ecrCost = (ECR_STORAGE_PER_GB * 5) * mult;
            items.add(lineItem("Amazon ECR", "Container image storage", "5 GB", ecrCost));
        }

        boolean multiAz = config.dbInstanceCount() != null && config.dbInstanceCount() >= 2;
        double avgAcu = ((config.dbMinCapacityAcu() != null ? config.dbMinCapacityAcu() : 0.5)
                + (config.dbMaxCapacityAcu() != null ? config.dbMaxCapacityAcu() : 2.0)) / 2.0;
        int dbInstanceCount = config.dbInstanceCount() != null ? config.dbInstanceCount() : 1;
        double rdsCost = avgAcu * AURORA_ACU_HOURLY * 730 * dbInstanceCount * mult;
        String dbConfigLabel = String.format("Aurora Serverless v2, %.1f-%.1f ACU%s",
                config.dbMinCapacityAcu() != null ? config.dbMinCapacityAcu() : 0.5,
                config.dbMaxCapacityAcu() != null ? config.dbMaxCapacityAcu() : 2.0,
                multiAz ? " (HA, " + dbInstanceCount + " instances)" : "");
        items.add(lineItem("Aurora PostgreSQL (Serverless v2)", dbConfigLabel, String.valueOf(dbInstanceCount), rdsCost));

        double redisCost = REDIS_FLAT_MONTHLY * mult;
        items.add(lineItem("ElastiCache Redis", "cache.t3.small-equivalent", "1", redisCost));

        int storageGb = config.s3StorageGb() != null ? config.s3StorageGb() : 20;
        String storageClass = config.s3StorageClass() != null ? config.s3StorageClass() : "STANDARD";
        double s3Cost = (S3_STORAGE_PER_GB * storageGb) * mult;
        items.add(lineItem("Amazon S3", titleCase(storageClass) + " storage", storageGb + " GB", s3Cost));

        if (!Boolean.FALSE.equals(config.cloudfrontEnabled())) {
            double cloudfrontCost = CLOUDFRONT_BASE * mult;
            items.add(lineItem("CloudFront", "CDN, light-moderate traffic", "1 distribution", cloudfrontCost));
        }

        if (Boolean.TRUE.equals(config.wafEnabled())) {
            double wafCost = OPTIONAL_SERVICE_BASE_COST.getOrDefault("WAF", 6.00) * mult;
            items.add(lineItem("AWS WAF", "Web ACL, managed rule groups", "1", wafCost));
        }

        double cloudwatchCost = CLOUDWATCH_BASE * mult;
        items.add(lineItem("CloudWatch", "Dashboards, alarms, logs", "1", cloudwatchCost));

        int natCount = config.natGatewayCount() != null ? config.natGatewayCount() : 1;
        double natCost = (NAT_GATEWAY_COST * natCount) * mult;
        items.add(lineItem("NAT Gateway", "Private subnet egress", String.valueOf(natCount), natCost));

        double dataTransferCost = (DATA_TRANSFER_PER_GB * DATA_TRANSFER_BASELINE_GB) * mult;
        items.add(lineItem("Data Transfer", "Outbound to internet", DATA_TRANSFER_BASELINE_GB + " GB", dataTransferCost));

        Set<String> recommended = extractRecommendedServices(assessment);
        for (String service : recommended) {
            if (SUPPORTING_CORE_SERVICES.contains(service) || "WAF".equals(service)) continue;
            Double base = OPTIONAL_SERVICE_BASE_COST.get(service);
            if (base != null) {
                items.add(lineItem(titleCase(service), "Usage-based, light baseline", "-", base * mult));
            }
        }

        double totalMonthly = items.stream().mapToDouble(CostEstimationResult.CostLineItem::monthlyCost).sum();
        double finalTotal = totalMonthly;

        List<CostEstimationResult.CostLineItem> finalItems = items.stream()
                .map(i -> new CostEstimationResult.CostLineItem(i.service(), i.configuration(), i.quantity(),
                        round(i.monthlyCost()), round(finalTotal > 0 ? (i.monthlyCost() / finalTotal) * 100 : 0)))
                .toList();

        List<CostEstimationResult.CostDriver> topDrivers = finalItems.stream()
                .sorted(Comparator.comparingDouble(CostEstimationResult.CostLineItem::monthlyCost).reversed())
                .limit(3)
                .map(i -> new CostEstimationResult.CostDriver(i.service(), i.monthlyCost(), i.percentOfTotal()))
                .toList();

        List<String> assumptions = new ArrayList<>();
        assumptions.add("AWS Region: " + regionInfo.displayName() + " (" + regionInfo.code() + ")");
        assumptions.add("Target compute platform: " + platformInfo.displayLabel());
        assumptions.add("On-demand pricing (no Reserved Instances or Savings Plans)");
        assumptions.add(dbConfigLabel);
        assumptions.add("Data transfer estimated at " + DATA_TRANSFER_BASELINE_GB + " GB/month outbound");
        assumptions.add("Usage-based services (Lambda invocations, SQS, EventBridge, etc.) reflect a light-usage "
                + "baseline, not a workload-specific projection");

        return new CostEstimationResult(
                regionInfo.code(),
                regionInfo.displayName(),
                platformInfo.displayLabel(),
                finalItems,
                round(totalMonthly),
                round(totalMonthly * 12),
                topDrivers,
                assumptions,
                buildOptimizationTips(platform),
                "This is an estimated AWS cost based on the configured target architecture and assumptions "
                        + "and is not a guaranteed AWS bill.",
                "Approximate static pricing, ap-south-1 baseline with regional multipliers - 2026"
        );
    }

    private void addEcsFargateCost(List<CostEstimationResult.CostLineItem> items, InfrastructureConfig config, double mult) {
        int taskCount = config.taskCount() != null ? config.taskCount() : 2;
        double cost = ECS_PRICING.getOrDefault("512_1024", 18.79) * taskCount * mult;
        items.add(lineItem("Amazon ECS (Fargate)", "512 CPU / 1024 MB, " + taskCount + " task(s)",
                String.valueOf(taskCount), cost));
    }

    private void addEcsEc2Cost(List<CostEstimationResult.CostLineItem> items, InfrastructureConfig config, double mult) {
        int instanceCount = config.taskCount() != null ? config.taskCount() : 2;
        String instanceType = config.instanceType() != null ? config.instanceType() : "t3.medium";
        double cost = EC2_INSTANCE_PRICING.getOrDefault(instanceType, 30.37) * instanceCount * mult;
        items.add(lineItem("Amazon ECS on EC2", instanceType + " x " + instanceCount, String.valueOf(instanceCount), cost));
    }

    private void addEksCost(List<CostEstimationResult.CostLineItem> items, InfrastructureConfig config, double mult) {
        double clusterCost = EKS_CLUSTER_HOURLY * 730 * mult;
        items.add(lineItem("Amazon EKS Control Plane", "AWS-managed", "1 cluster", clusterCost));

        int nodeCount = config.nodeCount() != null ? config.nodeCount() : 2;
        String instanceType = config.instanceType() != null ? config.instanceType() : "t3.medium";
        double nodeCost = EC2_INSTANCE_PRICING.getOrDefault(instanceType, 30.37) * nodeCount * mult;
        items.add(lineItem("EKS Managed Node Group", instanceType + " x " + nodeCount, String.valueOf(nodeCount), nodeCost));
    }

    private void addLambdaCost(List<CostEstimationResult.CostLineItem> items, InfrastructureConfig config, double mult) {
        long invocations = config.monthlyInvocations() != null ? config.monthlyInvocations() : 1_000_000L;
        int memoryMb = config.lambdaMemoryMb() != null ? config.lambdaMemoryMb() : 512;
        double avgDurationSeconds = LAMBDA_DEFAULT_AVG_DURATION_MS / 1000.0;
        double gbSeconds = invocations * avgDurationSeconds * (memoryMb / 1024.0);
        double requestCost = (invocations / 1_000_000.0) * LAMBDA_PRICE_PER_MILLION_REQUESTS * mult;
        double computeCost = gbSeconds * LAMBDA_PRICE_PER_GB_SECOND * mult;
        items.add(lineItem("AWS Lambda", memoryMb + " MB, ~" + (int) LAMBDA_DEFAULT_AVG_DURATION_MS + "ms avg duration",
                String.format("%,d invocations/mo", invocations), requestCost + computeCost));

        double apiGatewayCost = (invocations / 1_000_000.0) * API_GATEWAY_PER_MILLION_REQUESTS * mult;
        items.add(lineItem("Amazon API Gateway", "HTTP API",
                String.format("%,d requests/mo", invocations), apiGatewayCost));
    }

    private void addEc2Cost(List<CostEstimationResult.CostLineItem> items, InfrastructureConfig config, double mult) {
        int instanceCount = config.taskCount() != null ? config.taskCount() : 2;
        String instanceType = config.instanceType() != null ? config.instanceType() : "t3.small";
        double cost = EC2_INSTANCE_PRICING.getOrDefault(instanceType, 15.18) * instanceCount * mult;
        items.add(lineItem("Amazon EC2", instanceType + " x " + instanceCount, String.valueOf(instanceCount), cost));
    }

    private List<String> buildOptimizationTips(Project.ComputePlatform platform) {
        List<String> tips = new ArrayList<>();
        switch (platform) {
            case ECS_FARGATE -> {
                tips.add("Use Fargate Spot for non-production workloads: save up to 70% on compute");
                tips.add("Right-size task CPU/memory based on actual CloudWatch utilization after go-live");
            }
            case ECS_EC2 -> {
                tips.add("Consider Reserved Instances or a Savings Plan for the underlying EC2 capacity: save up to 40%");
                tips.add("Use EC2 Spot capacity providers for fault-tolerant, non-production workloads");
            }
            case EKS -> {
                tips.add("Consider Graviton (arm64) node groups for better price/performance where your images support it");
                tips.add("Use Cluster Autoscaler or Karpenter to right-size node capacity to actual pod demand");
            }
            case LAMBDA -> {
                tips.add("Right-size function memory - Lambda cost scales with memory x duration, not just duration");
                tips.add("Use Provisioned Concurrency only where cold-start latency is genuinely business-critical - it's billed continuously");
            }
            case EC2 -> {
                tips.add("Consider Reserved Instances or Savings Plans for steady-state capacity: save up to 40%");
                tips.add("Use Auto Scaling to match capacity to actual demand rather than static sizing");
            }
        }
        tips.add("Enable S3 Intelligent-Tiering for storage: save up to 30% on infrequently-accessed data");
        tips.add("Review NAT Gateway usage - consider VPC endpoints for S3/DynamoDB to reduce data-processing charges");
        return tips;
    }

    private CostEstimationResult.CostLineItem lineItem(String service, String configuration, String quantity, double monthlyCost) {
        return new CostEstimationResult.CostLineItem(service, configuration, quantity, round(monthlyCost), 0);
    }

    // Mirrors AIAssessmentService.SUPPORTING_CORE_SERVICES / TerraformService's
    // copy of the same extraction pattern - defensive fallback to the
    // supporting core for assessments generated before this feature existed.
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

    public Map<String, Object> generateMigrationGuide(UUID projectId) {
        log.info("Generating migration guide for project {}", projectId);

        Assessment assessment = assessmentRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment for project", projectId));

        AnalysisResult analysis = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Analysis for project", projectId));

        Map<String, Object> guide = new LinkedHashMap<>();
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
        guide.put("projectName", project.getName());
        guide.put("primaryLanguage", analysis.getPrimaryLanguage());
        guide.put("generatedAt", java.time.LocalDateTime.now().toString());

        // Drives the local-test step's build command, the health-check verify
        // step, and the language-specific prerequisite below - same detector
        // TerraformService uses, so all of these stay in sync with each other.
        AppStack appStack = appStackDetector.detect(project, analysis);

        // ---- Prerequisites: real install + verify commands per OS, not just a
        // tool/version table. The last entry is the detected stack's own build
        // tool, so the guide only asks for what this specific app actually needs.
        List<Map<String, Object>> prerequisites = new ArrayList<>();
        prerequisites.add(prereq("Git", "clone/manage the repository",
                List.of("sudo apt-get update && sudo apt-get install -y git   # Debian/Ubuntu",
                        "brew install git                                    # macOS"),
                List.of("winget install Git.Git"),
                "git --version"));
        prerequisites.add(prereq("AWS CLI v2", "authenticate and manage AWS resources",
                List.of("curl \"https://awscli.amazonaws.com/awscli-exe-linux-x86_64.zip\" -o \"awscliv2.zip\"",
                        "unzip awscliv2.zip && sudo ./aws/install",
                        "brew install awscli                                 # macOS alternative"),
                List.of("winget install Amazon.AWSCLI"),
                "aws --version"));
        prerequisites.add(prereq("Terraform 1.6+", "provision the generated infrastructure",
                List.of("wget -O- https://apt.releases.hashicorp.com/gpg | gpg --dearmor | sudo tee /usr/share/keyrings/hashicorp-archive-keyring.gpg",
                        "echo \"deb [signed-by=/usr/share/keyrings/hashicorp-archive-keyring.gpg] https://apt.releases.hashicorp.com $(lsb_release -cs) main\" | sudo tee /etc/apt/sources.list.d/hashicorp.list",
                        "sudo apt-get update && sudo apt-get install -y terraform",
                        "brew install terraform                              # macOS alternative"),
                List.of("winget install Hashicorp.Terraform"),
                "terraform --version"));
        prerequisites.add(prereq("Docker 24+", "build the container image locally and for ECR push",
                List.of("curl -fsSL https://get.docker.com | sh",
                        "brew install --cask docker                          # macOS alternative"),
                List.of("winget install Docker.DockerDesktop"),
                "docker info"));
        Map<String, Object> languagePrereq = languageBuildToolPrereq(appStack);
        if (languagePrereq != null) {
            prerequisites.add(languagePrereq);
        }
        guide.put("prerequisites", prerequisites);

        // ---- Migration Steps - each step carries separate command sets for
        // Linux/macOS (bash) and Windows (PowerShell), since $() substitution,
        // variable assignment, and quoting differ between the two shells.
        List<Map<String, Object>> steps = new ArrayList<>();
        int n = 1;

        steps.add(step(n++, "Configure AWS Credentials",
                "Set up AWS CLI with your account credentials",
                "5 minutes", null,
                List.of("aws configure --profile modernize",
                        "aws sts get-caller-identity --profile modernize"),
                List.of("aws configure --profile modernize",
                        "aws sts get-caller-identity --profile modernize")));

        steps.add(step(n++, "Download & Organize Your Bundle",
                "From the Infrastructure page, use \"Download All\" to get a zip containing "
                        + "main.tf, variables.tf, outputs.tf, terraform.tfvars, and a starter Dockerfile "
                        + "matched to your detected stack. Extract it into a project folder - this guide "
                        + "assumes that folder as your working directory from here on.",
                "5 minutes", null,
                List.of("mkdir -p ~/modernize/" + slug(project.getName()),
                        "cd ~/modernize/" + slug(project.getName()),
                        "unzip ~/Downloads/" + slug(project.getName()) + "-terraform.zip"),
                List.of("New-Item -ItemType Directory -Force -Path \"$HOME\\modernize\\" + slug(project.getName()) + "\"",
                        "Set-Location \"$HOME\\modernize\\" + slug(project.getName()) + "\"",
                        "Expand-Archive \"$HOME\\Downloads\\" + slug(project.getName()) + "-terraform.zip\" -DestinationPath .")));

        steps.add(step(n++, "Test Locally with Docker Compose",
                "Optional but recommended: build and run the generated Dockerfile against your actual "
                        + "application source before touching AWS, to confirm the image builds and starts "
                        + "correctly. Point this at your real source checkout, not the Terraform bundle folder - "
                        + "the Dockerfile expects your application code alongside it.",
                "10 minutes", "The starter Dockerfile's entry point may need adjusting for your app - "
                        + "see the comments inside it.",
                List.of("cp Dockerfile /path/to/your/application/source/",
                        "cd /path/to/your/application/source/",
                        "docker build -t " + slug(project.getName()) + ":local .",
                        "docker run --rm -p " + appStack.containerPort() + ":" + appStack.containerPort() + " " + slug(project.getName()) + ":local &",
                        "sleep 10 && curl http://localhost:" + appStack.containerPort() + appStack.healthCheckPath(),
                        "docker stop $(docker ps -q --filter ancestor=" + slug(project.getName()) + ":local)"),
                List.of("Copy-Item Dockerfile -Destination \"C:\\path\\to\\your\\application\\source\\\"",
                        "Set-Location \"C:\\path\\to\\your\\application\\source\\\"",
                        "docker build -t " + slug(project.getName()) + ":local .",
                        "Start-Process docker -ArgumentList \"run --rm -p " + appStack.containerPort() + ":" + appStack.containerPort() + " " + slug(project.getName()) + ":local\"",
                        "Start-Sleep -Seconds 10",
                        "Invoke-WebRequest -Uri \"http://localhost:" + appStack.containerPort() + appStack.healthCheckPath() + "\" -UseBasicParsing")));

        steps.add(step(n++, "Create Your Own Terraform Backend",
                "The generated main.tf references a placeholder S3 bucket for Terraform state - create "
                        + "your own bucket and lock table, then either edit the bucket name in main.tf's "
                        + "backend block or pass it via -backend-config below. This must be a bucket in your "
                        + "own AWS account, not shared with any other project.",
                "5 minutes", null,
                List.of("aws s3api create-bucket --bucket " + slug(project.getName()) + "-tfstate-$(aws sts get-caller-identity --query Account --output text) "
                                + "--region ap-south-1 --create-bucket-configuration LocationConstraint=ap-south-1",
                        "aws s3api put-bucket-versioning --bucket " + slug(project.getName()) + "-tfstate-$(aws sts get-caller-identity --query Account --output text) --versioning-configuration Status=Enabled",
                        "aws dynamodb create-table --table-name " + slug(project.getName()) + "-tflocks --attribute-definitions AttributeName=LockID,AttributeType=S "
                                + "--key-schema AttributeName=LockID,KeyType=HASH --billing-mode PAY_PER_REQUEST --region ap-south-1"),
                List.of("$AccountId = aws sts get-caller-identity --query Account --output text",
                        "aws s3api create-bucket --bucket \"" + slug(project.getName()) + "-tfstate-$AccountId\" --region ap-south-1 --create-bucket-configuration LocationConstraint=ap-south-1",
                        "aws s3api put-bucket-versioning --bucket \"" + slug(project.getName()) + "-tfstate-$AccountId\" --versioning-configuration Status=Enabled",
                        "aws dynamodb create-table --table-name " + slug(project.getName()) + "-tflocks --attribute-definitions AttributeName=LockID,AttributeType=S "
                                + "--key-schema AttributeName=LockID,KeyType=HASH --billing-mode PAY_PER_REQUEST --region ap-south-1")));

        steps.add(step(n++, "Initialize Terraform",
                "Initialize the backend using the bucket you just created",
                "5 minutes", null,
                List.of("terraform init -backend-config=\"bucket=" + slug(project.getName()) + "-tfstate-$(aws sts get-caller-identity --query Account --output text)\"",
                        "terraform validate"),
                List.of("terraform init -backend-config=\"bucket=" + slug(project.getName()) + "-tfstate-$AccountId\"",
                        "terraform validate")));

        steps.add(step(n++, "Review Terraform Plan",
                "Preview all AWS resources that will be created",
                "5 minutes", null,
                List.of("terraform plan -var-file=terraform.tfvars -out=tfplan",
                        "terraform show tfplan"),
                List.of("terraform plan -var-file=terraform.tfvars -out=tfplan",
                        "terraform show tfplan")));

        steps.add(step(n++, "Apply Infrastructure",
                "Create all target-architecture AWS resources for this application",
                "15-20 minutes", "This creates real AWS resources and incurs costs",
                List.of("terraform apply tfplan"),
                List.of("terraform apply tfplan")));

        steps.add(step(n++, "Save Terraform Outputs",
                "Capture the resource identifiers you'll need for every step below, so you don't have "
                        + "to re-run terraform output repeatedly",
                "1 minute", null,
                List.of("terraform output > ../deployment-outputs.txt",
                        "terraform output -json > ../deployment-outputs.json"),
                List.of("terraform output > ..\\deployment-outputs.txt",
                        "terraform output -json > ..\\deployment-outputs.json")));

        steps.add(step(n++, "Build & Push to ECR",
                "Build and push a Docker image for your " + analysis.getPrimaryLanguage() + " application to ECR. "
                        + "Use the same Dockerfile you already tested locally in the earlier step.",
                "10 minutes", null,
                List.of("ECR_URL=$(terraform output -raw ecr_repository_url)",
                        "docker build -t $ECR_URL:latest .",
                        "aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin $ECR_URL",
                        "docker push $ECR_URL:latest"),
                List.of("$EcrUrl = terraform output -raw ecr_repository_url",
                        "docker build -t \"$EcrUrl:latest\" .",
                        "aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin $EcrUrl",
                        "docker push \"$EcrUrl:latest\"")));

        steps.add(step(n++, "Deploy to ECS",
                "Update the ECS service to use the new container image",
                "5 minutes", null,
                List.of("CLUSTER=$(terraform output -raw ecs_cluster_name)",
                        "SERVICE=$(terraform output -raw ecs_service_name)",
                        "aws ecs update-service --cluster $CLUSTER --service $SERVICE --force-new-deployment --region ap-south-1"),
                List.of("$Cluster = terraform output -raw ecs_cluster_name",
                        "$Service = terraform output -raw ecs_service_name",
                        "aws ecs update-service --cluster $Cluster --service $Service --force-new-deployment --region ap-south-1")));

        steps.add(step(n++, "Verify Deployment",
                "Confirm the application, database, cache, and CDN are healthy and reachable "
                        + "(health check path below was set based on your detected stack: " + appStack.healthCheckPath() + " - "
                        + "adjust it if your app's actual health endpoint differs)",
                "5 minutes", null,
                List.of("ALB_DNS=$(terraform output -raw alb_dns_name)",
                        "curl http://$ALB_DNS" + appStack.healthCheckPath(),
                        "aws ecs describe-services --cluster $(terraform output -raw ecs_cluster_name) --services $(terraform output -raw ecs_service_name) --query 'services[0].runningCount'",
                        "aws cloudfront get-distribution --id $(terraform output -raw cdn_domain_name) --query 'Distribution.Status' 2>/dev/null || echo 'Check the CloudFront console for distribution status'"),
                List.of("$AlbDns = terraform output -raw alb_dns_name",
                        "Invoke-WebRequest -Uri \"http://$AlbDns" + appStack.healthCheckPath() + "\" -UseBasicParsing",
                        "aws ecs describe-services --cluster $(terraform output -raw ecs_cluster_name) --services $(terraform output -raw ecs_service_name) --query \"services[0].runningCount\"")));

        guide.put("steps", steps);
        guide.put("totalEstimatedTime", "70-80 minutes");

        // ---- Post-deployment checklist
        List<String> postDeploy = new ArrayList<>();
        postDeploy.add("Configure custom domain (Route 53 + ACM certificate)");
        postDeploy.add("Set up CI/CD pipeline (CodePipeline or GitHub Actions)");
        postDeploy.add("Enable container insights for monitoring");
        postDeploy.add("Configure auto-scaling policies");
        postDeploy.add("Set up database backups and maintenance windows");
        postDeploy.add("Review security groups and IAM policies");
        guide.put("postDeployment", postDeploy);

        // ---- Troubleshooting - written from real failure modes hit deploying
        // this exact target architecture, not generic boilerplate.
        List<Map<String, String>> troubleshooting = new ArrayList<>();
        troubleshooting.add(troubleshootingRow("terraform init fails with a backend/bucket error",
                "Verify the bucket name in main.tf's backend block (or your -backend-config flag) matches "
                        + "a bucket that actually exists in YOUR account - the generated default is a placeholder."));
        troubleshooting.add(troubleshootingRow("ECR push fails with \"no basic auth credentials\"",
                "Re-run the `aws ecr get-login-password | docker login ...` command - the token expires after 12 hours."));
        troubleshooting.add(troubleshootingRow("ECS tasks keep restarting / crash-looping",
                "Check CloudWatch logs first: `aws logs tail /ecs/" + slug(project.getName()) + "-<env> --since 10m`. "
                        + "The two most common causes are a wrong database password/secret reference and the "
                        + "container failing to bind the configured health_check_path."));
        troubleshooting.add(troubleshootingRow("ALB returns 503",
                "New tasks may still be starting - ECS needs a health-check grace period to pass before "
                        + "traffic routes to them. Wait 2-3 minutes; if it persists, check target group health "
                        + "in the EC2 console for the specific failure reason."));
        troubleshooting.add(troubleshootingRow("Database connection refused / authentication failed",
                "Confirm the ECS task's security group is allowed on port 5432 by the database's security "
                        + "group, and that the task is actually reading its password from the Secrets Manager "
                        + "secret (module.database.secret_arn) rather than a stale hardcoded value."));
        troubleshooting.add(troubleshootingRow("\"Cannot pull container image\"",
                "Verify the image tag pushed to ECR matches what the ECS task definition references, and "
                        + "that you pushed to the same account/region the cluster runs in."));
        troubleshooting.add(troubleshootingRow("Health check failing in the target group",
                "Confirm " + appStack.healthCheckPath() + " is actually served by your application on port "
                        + appStack.containerPort() + " - this was set based on your detected stack and may need "
                        + "adjusting if your app's real health endpoint differs."));
        guide.put("troubleshooting", troubleshooting);

        // ---- Cleanup
        Map<String, Object> cleanup = new LinkedHashMap<>();
        cleanup.put("stopCompute", Map.of(
                "description", "Stop paying for ECS Fargate compute while keeping the rest of the infrastructure",
                "commandsLinux", List.of(
                        "aws ecs update-service --cluster $(terraform output -raw ecs_cluster_name) "
                                + "--service $(terraform output -raw ecs_service_name) --desired-count 0 --region ap-south-1"),
                "commandsWindows", List.of(
                        "aws ecs update-service --cluster $(terraform output -raw ecs_cluster_name) "
                                + "--service $(terraform output -raw ecs_service_name) --desired-count 0 --region ap-south-1")
        ));
        cleanup.put("destroyEverything", Map.of(
                "description", "Tear down every resource this bundle created - do this when you're done testing to stop all charges",
                "commandsLinux", List.of("terraform destroy"),
                "commandsWindows", List.of("terraform destroy")
        ));
        guide.put("cleanup", cleanup);

        // ---- Cost tie-in: reuse the real, already-computed cost breakdown
        // rather than duplicating pricing logic here.
        try {
            CostEstimationResult costs = estimateCosts(projectId);
            Map<String, Object> costSummary = new LinkedHashMap<>();
            costSummary.put("monthlyEstimate", costs.monthlyCost());
            costSummary.put("note", "This is the AWS cost estimate for " + costs.platformLabel()
                    + " in " + costs.regionDisplayName() + ", based on the project's configured Infrastructure "
                    + "Configuration. See the Cost Estimation page for the full breakdown.");
            guide.put("costSummary", costSummary);
        } catch (Exception e) {
            log.warn("Could not attach cost summary to migration guide for project {}: {}", projectId, e.getMessage());
        }

        return guide;
    }

    private String slug(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9]", "-");
    }

    private Map<String, Object> prereq(String tool, String purpose, List<String> installLinux,
                                        List<String> installWindows, String verifyCommand) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("tool", tool);
        p.put("purpose", purpose);
        p.put("installLinux", installLinux);
        p.put("installWindows", installWindows);
        p.put("verifyCommand", verifyCommand);
        return p;
    }

    private Map<String, String> troubleshootingRow(String issue, String solution) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("issue", issue);
        row.put("solution", solution);
        return row;
    }

    // Only the app's own detected build tool is added to prerequisites -
    // evidence-based (from AppStackDetector), not a generic "install every
    // language's tooling" list.
    private Map<String, Object> languageBuildToolPrereq(AppStack appStack) {
        return switch (appStack.kind()) {
            case JAVA_MAVEN -> prereq("Java 21 + Maven", "build the application locally before containerizing",
                    List.of("sudo apt-get install -y openjdk-21-jdk maven", "brew install openjdk@21 maven"),
                    List.of("winget install Microsoft.OpenJDK.21", "winget install Apache.Maven"),
                    "mvn -version");
            case JAVA_GRADLE -> prereq("Java 21 + Gradle", "build the application locally before containerizing",
                    List.of("sudo apt-get install -y openjdk-21-jdk", "brew install openjdk@21"),
                    List.of("winget install Microsoft.OpenJDK.21"),
                    "./gradlew --version");
            case NODE -> prereq("Node.js 20 LTS", "install dependencies and build the application locally",
                    List.of("curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash - && sudo apt-get install -y nodejs",
                            "brew install node@20"),
                    List.of("winget install OpenJS.NodeJS.LTS"),
                    "node --version");
            case PYTHON_DJANGO, PYTHON_FLASK, PYTHON_FASTAPI, PYTHON_GENERIC -> prereq("Python 3.11+", "install dependencies and run the application locally",
                    List.of("sudo apt-get install -y python3 python3-pip python3-venv", "brew install python@3.11"),
                    List.of("winget install Python.Python.3.11"),
                    "python3 --version");
            case DOTNET_CORE -> prereq(".NET 8 SDK", "build the application locally before containerizing",
                    List.of("wget https://packages.microsoft.com/config/ubuntu/22.04/packages-microsoft-prod.deb -O packages-microsoft-prod.deb",
                            "sudo dpkg -i packages-microsoft-prod.deb && sudo apt-get update && sudo apt-get install -y dotnet-sdk-8.0"),
                    List.of("winget install Microsoft.DotNet.SDK.8"),
                    "dotnet --version");
            case PHP -> prereq("PHP 8+", "install dependencies and run the application locally",
                    List.of("sudo apt-get install -y php php-cli composer", "brew install php composer"),
                    List.of("winget install PHP.PHP"),
                    "php --version");
            default -> null;
        };
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Map<String, Object> step(int number, String title, String description, String estimatedTime,
                                      String note, List<String> commandsLinux, List<String> commandsWindows) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("step", number);
        s.put("title", title);
        s.put("description", description);
        s.put("estimatedTime", estimatedTime);
        if (note != null) {
            s.put("note", note);
        }
        s.put("commandsLinux", commandsLinux);
        s.put("commandsWindows", commandsWindows);
        return s;
    }
}

