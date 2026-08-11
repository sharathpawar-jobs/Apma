
package com.modernize.platform.service;

import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Assessment;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.model.Project;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CostEstimationService {

    private final AssessmentRepository assessmentRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final ProjectRepository projectRepository;
    private final AppStackDetector appStackDetector;

    // AWS Pricing (ap-south-1 Mumbai, as of 2026 - approximate USD/month)
    private static final Map<String, Double> ECS_PRICING = Map.of(
            "512_1024", 18.79,
            "1024_2048", 37.58,
            "2048_4096", 75.17,
            "4096_8192", 150.34
    );

    private static final Map<String, Double> RDS_PRICING = Map.of(
            "db.t3.micro", 12.41,
            "db.t3.small", 24.82,
            "db.t3.medium", 49.64,
            "db.r6g.large", 139.00,
            "db.r6g.xlarge", 278.00
    );

    private static final double ALB_BASE_COST = 22.27;
    private static final double ALB_LCU_COST = 5.84;
    private static final double S3_STORAGE_PER_GB = 0.025;
    private static final double ECR_STORAGE_PER_GB = 0.10;
    private static final double CLOUDWATCH_BASE = 10.00;
    private static final double NAT_GATEWAY_COST = 32.40;
    private static final double DATA_TRANSFER_PER_GB = 0.109;

    public Map<String, Object> estimateCosts(UUID projectId, String environment) {
        log.info("Estimating costs for project {} in env {}", projectId, environment);

        Assessment assessment = assessmentRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment for project", projectId));

        AnalysisResult analysis = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElse(null);

        boolean isProd = "prod".equals(environment);
        boolean isStaging = "staging".equals(environment);

        int desiredCount = isProd ? 3 : isStaging ? 2 : 1;
        String cpuMemKey = isProd ? "2048_4096" : isStaging ? "1024_2048" : "512_1024";
        String dbInstanceClass = isProd ? "db.r6g.large" : isStaging ? "db.t3.medium" : "db.t3.small";
        boolean multiAZ = isProd;

        double ecsCost = ECS_PRICING.getOrDefault(cpuMemKey, 18.79) * desiredCount;
        double rdsCost = RDS_PRICING.getOrDefault(dbInstanceClass, 24.82) * (multiAZ ? 2 : 1);
        double albCost = ALB_BASE_COST + (ALB_LCU_COST * (isProd ? 3 : 1));
        double s3Cost = S3_STORAGE_PER_GB * (isProd ? 100 : 20);
        double ecrCost = ECR_STORAGE_PER_GB * 5;
        double cloudwatchCost = CLOUDWATCH_BASE * (isProd ? 3 : 1);
        double natCost = NAT_GATEWAY_COST * (isProd ? 2 : 1);
        double dataTransferCost = DATA_TRANSFER_PER_GB * (isProd ? 500 : 50);

        double projectedTotal = ecsCost + rdsCost + albCost + s3Cost + ecrCost
                + cloudwatchCost + natCost + dataTransferCost;

        double complexityMultiplier = analysis != null ? analysis.getComplexityScore() : 3.0;
        double currentTotal = estimateCurrentCosts(complexityMultiplier, isProd);

        double monthlySavings = currentTotal - projectedTotal;
        double annualSavings = monthlySavings * 12;
        double savingsPercent = (monthlySavings / currentTotal) * 100;
        // Break-even only makes sense when the migration actually saves money each
        // month; otherwise there's no "even" to break, so surface null instead of
        // a nonsensical negative/overflowing month count.
        Integer breakEvenMonths = monthlySavings > 0
                ? (int) Math.ceil(projectedTotal * 3 / monthlySavings)
                : null;

        Map<String, Object> costReport = new LinkedHashMap<>();
        costReport.put("environment", environment);

        Map<String, Object> projected = new LinkedHashMap<>();
        projected.put("ecs_fargate", round(ecsCost));
        projected.put("rds_postgresql", round(rdsCost));
        projected.put("alb", round(albCost));
        projected.put("s3_storage", round(s3Cost));
        projected.put("ecr_registry", round(ecrCost));
        projected.put("cloudwatch", round(cloudwatchCost));
        projected.put("nat_gateway", round(natCost));
        projected.put("data_transfer", round(dataTransferCost));
        projected.put("total", round(projectedTotal));
        costReport.put("projectedMonthlyCost", projected);

        Map<String, Object> current = new LinkedHashMap<>();
        current.put("compute", round(currentTotal * 0.35));
        current.put("database_licensing", round(currentTotal * 0.20));
        current.put("storage", round(currentTotal * 0.10));
        current.put("networking", round(currentTotal * 0.05));
        current.put("os_licensing", round(currentTotal * 0.15));
        current.put("maintenance_labor", round(currentTotal * 0.15));
        current.put("total", round(currentTotal));
        costReport.put("currentEstimatedCost", current);

        Map<String, Object> savings = new LinkedHashMap<>();
        savings.put("monthly", round(monthlySavings));
        savings.put("annual", round(annualSavings));
        savings.put("percent", round(savingsPercent));
        savings.put("breakEvenMonths", breakEvenMonths);
        costReport.put("savings", savings);

        List<String> assumptions = new ArrayList<>();
        assumptions.add("Pricing based on AWS ap-south-1 (Mumbai) region");
        assumptions.add("On-demand pricing (no Reserved Instances or Savings Plans)");
        assumptions.add(desiredCount + " ECS task(s) running 24/7");
        assumptions.add(dbInstanceClass + " RDS instance" + (multiAZ ? " with Multi-AZ" : ""));
        assumptions.add("Data transfer estimated at " + (isProd ? "500" : "50") + " GB/month outbound");
        costReport.put("assumptions", assumptions);

        List<String> tips = new ArrayList<>();
        tips.add("Use Fargate Spot for non-production: save up to 70%");
        tips.add("Consider Reserved Instances for RDS: save up to 40%");
        tips.add("Enable S3 Intelligent-Tiering for storage: save up to 30%");
        tips.add("Use AWS Savings Plans for compute: save up to 25%");
        costReport.put("optimizationTips", tips);

        return costReport;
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
            Map<String, Object> costs = estimateCosts(projectId, "dev");
            Map<String, Object> costSummary = new LinkedHashMap<>();
            costSummary.put("monthlyEstimate", ((Map<?, ?>) costs.get("projectedMonthlyCost")).get("total"));
            costSummary.put("note", "This is the dev-environment estimate for the fixed core architecture only, "
                    + "before any additional AWS services this assessment recommended. See the Cost Estimation "
                    + "page for the full breakdown and prod-environment figures.");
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

    private double estimateCurrentCosts(double complexityScore, boolean isProd) {
        double baseCost = isProd ? 3000 : 1500;
        return baseCost * (complexityScore / 3.0) * 1.5;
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

