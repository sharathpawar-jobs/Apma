package com.modernize.platform.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modernize.platform.config.BedrockConfig;
import com.modernize.platform.dto.AssessmentResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.*;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.repository.AssessmentRepository;
import com.modernize.platform.repository.ProjectRepository;
import org.springframework.lang.Nullable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AIAssessmentService {

    // The only AWS services TerraformService knows how to actually provision.
    // The prompt constrains the model to select from exactly this list for
    // awsServicesRecommended - dynamism in *selection*, never in free-form
    // service naming, so Terraform generation can never drift from what the
    // assessment describes (the bug class already found and fixed once this
    // session for the fixed 9-module core).
    private static final Set<String> KNOWN_AWS_SERVICES = Set.of(
            "VPC", "ALB", "ECS_FARGATE", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
            "S3", "CLOUDFRONT", "CLOUDWATCH", "SQS", "SNS", "EVENTBRIDGE",
            "STEP_FUNCTIONS", "LAMBDA", "DYNAMODB", "WAF", "KMS",
            "BEDROCK", "TEXTRACT", "COMPREHEND", "TRANSCRIBE");

    private static final Set<String> FIXED_CORE_SERVICES = Set.of(
            "VPC", "ALB", "ECS_FARGATE", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
            "S3", "CLOUDFRONT", "CLOUDWATCH");

    @Nullable
    private final BedrockRuntimeClient bedrockRuntimeClient;
    private final BedrockConfig bedrockConfig;
    private final ProjectRepository projectRepository;
    private final AnalysisResultRepository analysisResultRepository;
    private final AssessmentRepository assessmentRepository;
    private final ObjectMapper objectMapper;

    @Async
    public void generateAssessmentAsync(UUID projectId) {
        log.info("Generating AI assessment for project: {}", projectId);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        // Guard: only allow assessment when project is in ANALYZED status
        if (project.getStatus() != Project.ProjectStatus.ANALYZED) {
            log.warn("Assessment skipped - project {} is in status {}, expected ANALYZED",
                    projectId, project.getStatus());
            return;
        }

        AnalysisResult analysis = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("AnalysisResult for project", projectId));

        try {
            project.setStatus(Project.ProjectStatus.ASSESSING);
            projectRepository.save(project);

            Assessment assessment;
            if (bedrockConfig.isMockEnabled()) {
                assessment = generateMockAssessment(project, analysis);
            } else {
                assessment = invokeBedrockForAssessment(project, analysis);
            }

            // Bedrock calls can take several seconds; if the project was
            // deleted in the meantime, don't resurrect it via save().
            if (!projectRepository.existsById(projectId)) {
                log.info("Project {} was deleted during assessment; discarding result.", projectId);
                return;
            }

            assessmentRepository.save(assessment);
            project.setStatus(Project.ProjectStatus.ASSESSED);
            projectRepository.save(project);

            log.info("Assessment generated for project: {}", projectId);
        } catch (Exception e) {
            log.error("Assessment generation failed for project: {}", projectId, e);
            project.setStatus(Project.ProjectStatus.FAILED);
            projectRepository.save(project);
        }
    }

    @Transactional(readOnly = true)
    public AssessmentResponse getLatestAssessment(UUID projectId) {
        Assessment assessment = assessmentRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment for project", projectId));
        return AssessmentResponse.fromEntity(assessment);
    }

    private Assessment invokeBedrockForAssessment(Project project, AnalysisResult analysis) throws Exception {
        String prompt = buildAssessmentPrompt(project, analysis);

        String requestBody = objectMapper.writeValueAsString(Map.of(
                "anthropic_version", "bedrock-2023-05-31",
                "max_tokens", bedrockConfig.getMaxTokens(),
                "temperature", bedrockConfig.getTemperature(),
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", prompt
                ))
        ));

        InvokeModelRequest request = InvokeModelRequest.builder()
                .modelId(bedrockConfig.getModelId())
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(requestBody))
                .build();

        InvokeModelResponse response = bedrockRuntimeClient.invokeModel(request);
        String responseBody = response.body().asUtf8String();

        Map<String, Object> responseMap = objectMapper.readValue(responseBody, new TypeReference<>() {});
        List<Map<String, Object>> content = (List<Map<String, Object>>) responseMap.get("content");
        String aiResponse = (String) content.get(0).get("text");

        return parseAIResponse(aiResponse, project);
    }

    private String buildAssessmentPrompt(Project project, AnalysisResult analysis) {
        String repositoryFacts = formatRepositoryFacts(analysis);

        return String.format("""
                You are an expert AWS cloud architect specializing in application modernization,
                applying the AWS Well-Architected Framework's six pillars: Operational Excellence,
                Security, Reliability, Performance Efficiency, Cost Optimization, and Sustainability.

                Analyze the following legacy application and provide a modernization assessment.
                Base every finding strictly on the evidence given below - do not assume
                infrastructure, tooling, or environments that are not present in the repository.

                The target infrastructure that will actually be provisioned (via generated Terraform)
                has a fixed core, so ground your reasoning in it rather than proposing a different
                one: an Application Load Balancer and Amazon ECS Fargate for compute, running in a
                private VPC subnet across multiple Availability Zones; Aurora PostgreSQL (Serverless
                v2) for the database with credentials in Secrets Manager; ElastiCache Redis for
                caching; S3 for object storage; CloudFront as the CDN in front of the ALB; and
                CloudWatch dashboards/alarms for monitoring. Beyond this fixed core, you may
                additionally recommend other AWS services ONLY from the closed list given in
                awsServicesRecommended below, and only when the repository gives concrete evidence
                supporting them - each additional service you add will actually be provisioned by
                generated Terraform, so an unjustified addition produces real unused infrastructure.

                ## Application Details
                - Name: %s
                - Primary Language: %s
                - Total Files: %d
                - Lines of Code: %d
                - Complexity Score: %.1f/10
                - Database: %s
                - Has Tests: %s
                - Frameworks: %s

                ## Repository Facts (computed deterministically by static analysis - treat these as
                ground truth, do not re-derive or contradict them; reason FROM them)
                %s

                ## Required Output (JSON format):
                {
                  "modernizationStrategy": "REPLATFORM|REFACTOR|REARCHITECT|REBUILD",
                  "readinessScore": 0-100,
                  "estimatedEffortWeeks": number,
                  "riskLevel": "LOW|MEDIUM|HIGH|CRITICAL",
                  "summary": "5-7 sentences. State the recommended strategy, then explicitly tie at
                    least three architecture decisions to specific Well-Architected pillars - e.g. why
                    Multi-AZ Aurora and ECS across AZs improves Reliability, why private subnets plus
                    Secrets Manager improves Security, why Fargate autoscaling improves both Performance
                    Efficiency and Cost Optimization, why CloudWatch dashboards/alarms support
                    Operational Excellence. Also name 1-2 concrete risk factors specific to THIS
                    application (referencing its actual complexity score, test coverage, detected
                    frameworks, or repository facts above - not generic boilerplate) and how the
                    migration plan mitigates them.",
                  "recommendations": [
                    {
                      "title": "Recommendation title",
                      "description": "Detailed description specific to this application (reference its
                        actual language/framework/complexity/repository facts where relevant, not
                        generic advice). Name the Well-Architected pillar(s) this recommendation
                        primarily addresses (e.g. 'Security pillar: ...').",
                      "category": "COMPUTE|DATABASE|STORAGE|NETWORKING|SECURITY|MONITORING|CICD|CONTAINERIZATION|CACHE|PERFORMANCE|ARCHITECTURE|COST|MIGRATION|OTHER",
                      "priority": "HIGH|MEDIUM|LOW",
                      "effortEstimate": "X weeks",
                      "awsServices": "Service1, Service2"
                    }
                  ],
                  "targetArchitecture": {
                    "compute": "ECS Fargate",
                    "database": "Aurora PostgreSQL (Serverless v2)",
                    "cache": "ElastiCache Redis",
                    "storage": "S3",
                    "cdn": "CloudFront",
                    "monitoring": "CloudWatch",
                    "networking": "VPC, Multi-AZ private subnets, ALB"
                  },
                  "migrationPhases": [
                    {
                      "phase": 1,
                      "name": "Phase name",
                      "duration": "X weeks",
                      "description": "What happens in this phase, specific to this application"
                    }
                  ],
                  "scores": {
                    "overallModernizationScore": 0-100,
                    "microservicesReadiness": 0-100,
                    "containerizationReadiness": 0-100,
                    "kubernetesReadiness": 0-100,
                    "securityScore": 0-100,
                    "codeQualityScore": 0-100,
                    "devOpsReadiness": 0-100,
                    "iacReadiness": 0-100,
                    "cloudNativeReadiness": 0-100
                  },
                  "monolithAssessment": {
                    "type": "MODULAR_MONOLITH|LAYERED_MONOLITH|DISTRIBUTED_MONOLITH|SERVICE_ORIENTED",
                    "couplingScore": 0-10,
                    "complexityScore": 0-10,
                    "reasoning": "1-2 sentences citing the repository facts above"
                  },
                  "microservicesDecomposition": {
                    "candidateServices": ["User Service", "Order Service", "..."],
                    "boundedContexts": "1-2 sentences explaining the decomposition logic for THIS app"
                  },
                  "containerizationAssessment": "2-3 sentences - reference the repository's actual
                    Dockerfile/config-externalization/statelessness facts above",
                  "kubernetesAssessment": {
                    "recommendation": "ECS|EKS|FARGATE",
                    "reasoning": "1-2 sentences"
                  },
                  "codeQualityAssessment": "2-3 sentences",
                  "securityAssessment": "2-3 sentences grounded in the static security scan findings
                    above - reference specific findings by file/line if any exist, otherwise state
                    plainly that the scan found none (do not invent findings)",
                  "apiMaturityAssessment": "1-2 sentences based on the detected API endpoints/OpenAPI facts",
                  "devOpsAssessment": "1-2 sentences referencing whether CI/CD config was found",
                  "iacAssessment": "1-2 sentences referencing whether Terraform/CloudFormation/CDK was found",
                  "technicalRisks": {
                    "high": ["specific risk grounded in the facts above"],
                    "medium": ["..."],
                    "low": ["..."]
                  },
                  "aiModernizationOpportunities": [
                    {"service": "BEDROCK|TEXTRACT|COMPREHEND|TRANSCRIBE|Q_BUSINESS",
                     "opportunity": "why this fits, citing concrete code evidence - e.g. Textract only
                       if the app handles document/PDF uploads, Comprehend only for free-text/NLP
                       processing, Transcribe only for audio/video handling"}
                  ],
                  "roadmap": [
                    {"phase": 1, "name": "Assessment & Remediation", "focus": "1 sentence"},
                    {"phase": 2, "name": "Containerization", "focus": "1 sentence"},
                    {"phase": 3, "name": "Microservices Decomposition", "focus": "1 sentence"},
                    {"phase": 4, "name": "AWS Migration", "focus": "1 sentence"},
                    {"phase": 5, "name": "Optimization", "focus": "1 sentence"}
                  ],
                  "awsServicesRecommended": ["VPC","ALB","ECS_FARGATE","AURORA_POSTGRESQL","ELASTICACHE_REDIS","S3","CLOUDFRONT","CLOUDWATCH"]
                }

                Provide 6-8 recommendations in total, and make sure across all of them you cover at
                least five of the six Well-Architected pillars (Operational Excellence, Security,
                Reliability, Performance Efficiency, Cost Optimization, Sustainability) - not just
                cost and containerization.

                Provide 4-6 migrationPhases that respect real infrastructure dependencies, in this
                order: (1) containerize the application, (2) provision the target infrastructure
                (VPC/networking/ECS) BEFORE any phase that migrates data into it - you cannot migrate
                a database into infrastructure that doesn't exist yet, (3) migrate the database into
                the now-provisioned Aurora instance, (4) wire up CI/CD and observability, (5) test,
                (6) cut over traffic gradually. Merge or split these where it makes sense for THIS
                application's size/complexity, but never place a data-migration or cutover phase
                before the infrastructure phase it depends on. Phase durations should sum to
                approximately estimatedEffortWeeks.

                awsServicesRecommended is a closed enum - it MUST always contain exactly these 8 core
                values: VPC, ALB, ECS_FARGATE, AURORA_POSTGRESQL, ELASTICACHE_REDIS, S3, CLOUDFRONT,
                CLOUDWATCH. You MAY additionally include any of: SQS, SNS, EVENTBRIDGE, STEP_FUNCTIONS,
                LAMBDA, DYNAMODB, WAF, KMS, BEDROCK, TEXTRACT, COMPREHEND, TRANSCRIBE - but ONLY when
                the repository facts or a specific recommendation above justifies it. Never invent a
                service name outside this exact list; anything else will be silently discarded. If you
                include BEDROCK, TEXTRACT, COMPREHEND, or TRANSCRIBE here, there must be a matching
                entry in aiModernizationOpportunities explaining why. aiModernizationOpportunities
                should be an empty array if nothing in the codebase genuinely supports any of these -
                do not force a recommendation to fill the array.

                Provide the assessment as valid JSON only - no prose before or after the JSON object.
                """,
                project.getName(),
                analysis.getPrimaryLanguage(),
                analysis.getTotalFiles(),
                analysis.getTotalLinesOfCode(),
                analysis.getComplexityScore(),
                analysis.getDatabaseType(),
                analysis.getHasTests(),
                analysis.getFrameworksDetected(),
                repositoryFacts
        );
    }

    @SuppressWarnings("unchecked")
    private String formatRepositoryFacts(AnalysisResult analysis) {
        Map<String, Object> pattern = analysis.getArchitecturePattern();
        Map<String, Object> inventory = pattern != null
                ? (Map<String, Object>) pattern.get("repositoryInventory") : null;
        if (inventory == null) {
            return "- No repository inventory available (analysis predates this feature or found nothing).";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("- Classes: ").append(inventory.getOrDefault("classCount", 0))
                .append(", Interfaces: ").append(inventory.getOrDefault("interfaceCount", 0))
                .append(", Controllers: ").append(inventory.getOrDefault("controllerCount", 0))
                .append(", API endpoints: ").append(inventory.getOrDefault("apiEndpointCount", 0))
                .append(", Config files: ").append(inventory.getOrDefault("configFileCount", 0))
                .append(", Build modules: ").append(inventory.getOrDefault("moduleCount", 1)).append("\n");
        sb.append("- Dockerfile: ").append(inventory.getOrDefault("hasDockerfile", false))
                .append(", docker-compose: ").append(inventory.getOrDefault("hasDockerCompose", false))
                .append(", Kubernetes manifests: ").append(inventory.getOrDefault("hasKubernetesManifests", false))
                .append("\n");
        sb.append("- Terraform: ").append(inventory.getOrDefault("hasTerraform", false))
                .append(", CloudFormation: ").append(inventory.getOrDefault("hasCloudFormation", false))
                .append(", CDK: ").append(inventory.getOrDefault("hasCdk", false))
                .append(", CI/CD pipeline config: ").append(inventory.getOrDefault("hasCiCd", false))
                .append("\n");
        sb.append("- README: ").append(inventory.getOrDefault("hasReadme", false))
                .append(", OpenAPI/Swagger spec: ").append(inventory.getOrDefault("hasOpenApiSpec", false))
                .append("\n");

        List<Map<String, Object>> findings = (List<Map<String, Object>>)
                inventory.getOrDefault("securityFindings", List.of());
        if (findings.isEmpty()) {
            sb.append("- Static security scan: no hardcoded-credential or SQL-concatenation patterns found.\n");
        } else {
            sb.append("- Static security scan findings (evidence only, never the matched secret text):\n");
            int shown = 0;
            for (Map<String, Object> f : findings) {
                if (shown >= 15) {
                    sb.append("  - ...and ").append(findings.size() - shown).append(" more\n");
                    break;
                }
                sb.append("  - ").append(f.get("file")).append(":").append(f.get("line"))
                        .append(" - ").append(f.get("type"))
                        .append(" (confidence: ").append(f.get("confidence")).append(")\n");
                shown++;
            }
        }
        return sb.toString();
    }

    private Assessment parseAIResponse(String aiResponse, Project project) throws Exception {
        // Extract JSON from response
        String json = aiResponse;
        int fenceStart = aiResponse.indexOf("```json");
        if (fenceStart != -1) {
            String afterFence = aiResponse.substring(fenceStart + 7);
            int fenceEnd = afterFence.indexOf("```");
            json = fenceEnd != -1 ? afterFence.substring(0, fenceEnd) : afterFence;
        }

        Map<String, Object> parsed = objectMapper.readValue(json.trim(), new TypeReference<>() {});

        Assessment assessment = Assessment.builder()
                .project(project)
                .modernizationStrategy(parseStrategySafe((String) parsed.get("modernizationStrategy")))
                .readinessScore(((Number) parsed.get("readinessScore")).doubleValue())
                .estimatedEffortWeeks(((Number) parsed.get("estimatedEffortWeeks")).intValue())
                .riskLevel(parseRiskLevelSafe((String) parsed.get("riskLevel")))
                .summary((String) parsed.get("summary"))
                .targetArchitecture((Map<String, Object>) parsed.get("targetArchitecture"))
                .migrationPhases((List<Map<String, Object>>) parsed.get("migrationPhases"))
                .scores((Map<String, Object>) parsed.get("scores"))
                .detailedFindings(extractDetailedFindings(parsed))
                .build();

        // Parse recommendations
        List<Map<String, Object>> recs = (List<Map<String, Object>>) parsed.get("recommendations");
        if (recs != null) {
            for (int i = 0; i < recs.size(); i++) {
                Map<String, Object> rec = recs.get(i);
                Recommendation recommendation = Recommendation.builder()
                        .assessment(assessment)
                        .title((String) rec.get("title"))
                        .description((String) rec.get("description"))
                        .category(parseCategorySafe((String) rec.get("category")))
                        .priority(parsePrioritySafe((String) rec.get("priority")))
                        .effortEstimate((String) rec.get("effortEstimate"))
                        .awsServices((String) rec.get("awsServices"))
                        .isAutomated(false)
                        .sortOrder(i)
                        .build();
                assessment.getRecommendations().add(recommendation);
            }
        }

        return assessment;
    }

    private Assessment generateMockAssessment(Project project, AnalysisResult analysis) {
        Assessment assessment = Assessment.builder()
                .project(project)
                .modernizationStrategy(Assessment.ModernizationStrategy.REFACTOR)
                .readinessScore(72.5)
                .estimatedEffortWeeks(12)
                .riskLevel(Assessment.RiskLevel.MEDIUM)
                .summary("Application is suitable for modernization using a refactoring strategy. "
                        + "The codebase has moderate complexity and can be incrementally migrated to "
                        + "a containerized microservices architecture on AWS ECS Fargate.")
                .targetArchitecture(Map.of(
                        "compute", "ECS Fargate",
                        "database", "Aurora PostgreSQL",
                        "cache", "ElastiCache Redis",
                        "storage", "S3",
                        "loadBalancer", "Application Load Balancer",
                        "cdn", "CloudFront",
                        "monitoring", "CloudWatch + X-Ray"
                ))
                .migrationPhases(List.of(
                        Map.of("phase", 1, "name", "Containerization",
                                "duration", "3 weeks", "description", "Dockerize the application"),
                        Map.of("phase", 2, "name", "Infrastructure Setup",
                                "duration", "2 weeks", "description", "Deploy VPC, networking, and the ECS cluster"),
                        Map.of("phase", 3, "name", "Database Migration",
                                "duration", "2 weeks", "description", "Provision Aurora PostgreSQL and migrate data into it"),
                        Map.of("phase", 4, "name", "CI/CD Pipeline",
                                "duration", "1 week", "description", "Set up CodePipeline"),
                        Map.of("phase", 5, "name", "Testing & Validation",
                                "duration", "2 weeks", "description", "Integration and performance testing"),
                        Map.of("phase", 6, "name", "Cutover",
                                "duration", "2 weeks", "description", "Gradual traffic migration")
                ))
                .scores(Map.of(
                        "overallModernizationScore", 68,
                        "microservicesReadiness", 55,
                        "containerizationReadiness", 72,
                        "kubernetesReadiness", 60,
                        "securityScore", 64,
                        "codeQualityScore", 70,
                        "devOpsReadiness", 50,
                        "iacReadiness", 45,
                        "cloudNativeReadiness", 58
                ))
                .detailedFindings(mockDetailedFindings())
                .build();

        // Add recommendations
        List<Recommendation> recommendations = List.of(
                Recommendation.builder()
                        .assessment(assessment)
                        .title("Containerize Application with Docker")
                        .description("Create multi-stage Dockerfile optimized for production. Use Amazon ECR for image storage.")
                        .category(Recommendation.RecommendationCategory.CONTAINERIZATION)
                        .priority(Recommendation.Priority.HIGH)
                        .effortEstimate("1 week")
                        .awsServices("ECR, ECS Fargate")
                        .isAutomated(true)
                        .sortOrder(0)
                        .build(),
                Recommendation.builder()
                        .assessment(assessment)
                        .title("Migrate Database to Aurora PostgreSQL")
                        .description("Use AWS DMS for zero-downtime migration from current database to Aurora PostgreSQL Serverless v2.")
                        .category(Recommendation.RecommendationCategory.DATABASE)
                        .priority(Recommendation.Priority.HIGH)
                        .effortEstimate("2 weeks")
                        .awsServices("Aurora PostgreSQL, DMS, Secrets Manager")
                        .isAutomated(false)
                        .sortOrder(1)
                        .build(),
                Recommendation.builder()
                        .assessment(assessment)
                        .title("Implement Application Load Balancer")
                        .description("Deploy ALB with path-based routing, health checks, and SSL termination using ACM certificates.")
                        .category(Recommendation.RecommendationCategory.NETWORKING)
                        .priority(Recommendation.Priority.HIGH)
                        .effortEstimate("3 days")
                        .awsServices("ALB, ACM, Route 53")
                        .isAutomated(true)
                        .sortOrder(2)
                        .build(),
                Recommendation.builder()
                        .assessment(assessment)
                        .title("Set Up CI/CD with CodePipeline")
                        .description("Automate build, test, and deployment using AWS CodePipeline with CodeBuild and ECS deploy action.")
                        .category(Recommendation.RecommendationCategory.CICD)
                        .priority(Recommendation.Priority.MEDIUM)
                        .effortEstimate("1 week")
                        .awsServices("CodePipeline, CodeBuild, ECR")
                        .isAutomated(true)
                        .sortOrder(3)
                        .build(),
                Recommendation.builder()
                        .assessment(assessment)
                        .title("Implement Comprehensive Monitoring")
                        .description("Configure CloudWatch dashboards, alarms, X-Ray tracing, and centralized logging.")
                        .category(Recommendation.RecommendationCategory.MONITORING)
                        .priority(Recommendation.Priority.MEDIUM)
                        .effortEstimate("3 days")
                        .awsServices("CloudWatch, X-Ray, CloudWatch Logs")
                        .isAutomated(true)
                        .sortOrder(4)
                        .build()
        );

        assessment.setRecommendations(new ArrayList<>(recommendations));
        return assessment;
    }

    // Pulls the interpretive 19-category fields (everything that doesn't already
    // have a dedicated Assessment column) into one jsonb blob. Missing/malformed
    // sub-fields are skipped, never thrown - a bad "roadmap" section must not
    // fail parsing of an otherwise-valid assessment. awsServicesRecommended is
    // validated against the known catalog here: this is the one place that
    // enforces "the AI selects, it never invents" before TerraformService ever
    // sees the list.
    @SuppressWarnings("unchecked")
    private Map<String, Object> extractDetailedFindings(Map<String, Object> parsed) {
        Map<String, Object> details = new LinkedHashMap<>();
        List<String> passthroughKeys = List.of(
                "monolithAssessment", "microservicesDecomposition", "containerizationAssessment",
                "kubernetesAssessment", "codeQualityAssessment", "securityAssessment",
                "apiMaturityAssessment", "devOpsAssessment", "iacAssessment",
                "technicalRisks", "aiModernizationOpportunities", "roadmap");
        for (String key : passthroughKeys) {
            Object value = parsed.get(key);
            if (value != null) {
                details.put(key, value);
            }
        }

        Set<String> validated = new LinkedHashSet<>();
        Object rawServices = parsed.get("awsServicesRecommended");
        if (rawServices instanceof List<?> list) {
            for (Object item : list) {
                String service = String.valueOf(item).toUpperCase().trim();
                if (KNOWN_AWS_SERVICES.contains(service)) {
                    validated.add(service);
                } else {
                    log.warn("Dropping unrecognized AWS service '{}' from assessment - not in the known catalog", service);
                }
            }
        }
        // The fixed core is always actually provisioned regardless of what the
        // model returned, so it must always be reflected here too.
        validated.addAll(FIXED_CORE_SERVICES);
        details.put("awsServicesRecommended", new ArrayList<>(validated));

        return details;
    }

    private Map<String, Object> mockDetailedFindings() {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("monolithAssessment", Map.of(
                "type", "LAYERED_MONOLITH",
                "couplingScore", 6,
                "complexityScore", 5,
                "reasoning", "Mock data: moderate size with a conventional layered structure."));
        details.put("microservicesDecomposition", Map.of(
                "candidateServices", List.of("User Service", "Order Service", "Notification Service"),
                "boundedContexts", "Mock data: decomposition candidates based on typical domain boundaries."));
        details.put("containerizationAssessment", "Mock data: no Dockerfile detected; configuration is partially externalized.");
        details.put("kubernetesAssessment", Map.of("recommendation", "ECS_FARGATE", "reasoning", "Mock data: simplest fit for this workload's scale."));
        details.put("codeQualityAssessment", "Mock data: moderate complexity, no major code smells flagged.");
        details.put("securityAssessment", "Mock data: static scan found no hardcoded-credential patterns.");
        details.put("apiMaturityAssessment", "Mock data: REST APIs present without explicit versioning.");
        details.put("devOpsAssessment", "Mock data: no CI/CD pipeline configuration detected.");
        details.put("iacAssessment", "Mock data: no Terraform/CloudFormation/CDK detected in the source repository.");
        details.put("technicalRisks", Map.of(
                "high", List.of("No automated CI/CD pipeline"),
                "medium", List.of("Moderate code complexity"),
                "low", List.of("Minor dependency version drift")));
        details.put("aiModernizationOpportunities", List.of());
        details.put("roadmap", List.of(
                Map.of("phase", 1, "name", "Assessment & Remediation", "focus", "Address findings from this report"),
                Map.of("phase", 2, "name", "Containerization", "focus", "Build and validate the Docker image"),
                Map.of("phase", 3, "name", "Microservices Decomposition", "focus", "Extract the candidate services above"),
                Map.of("phase", 4, "name", "AWS Migration", "focus", "Provision infrastructure and migrate data"),
                Map.of("phase", 5, "name", "Optimization", "focus", "Tune cost, performance, and reliability")));
        details.put("awsServicesRecommended", new ArrayList<>(FIXED_CORE_SERVICES));
        return details;
    }

    private Recommendation.RecommendationCategory parseCategorySafe(String category) {
        try {
            return Recommendation.RecommendationCategory.valueOf(category.toUpperCase().replace(" ", "_").replace("-", "_"));
        } catch (Exception e) {
            log.warn("Unknown recommendation category: {}, defaulting to OTHER", category);
            return Recommendation.RecommendationCategory.OTHER;
        }
    }

    private Recommendation.Priority parsePrioritySafe(String priority) {
        try {
            return Recommendation.Priority.valueOf(priority.toUpperCase());
        } catch (Exception e) {
            log.warn("Unknown priority: {}, defaulting to MEDIUM", priority);
            return Recommendation.Priority.MEDIUM;
        }
    }

    private Assessment.ModernizationStrategy parseStrategySafe(String strategy) {
        try {
            return Assessment.ModernizationStrategy.valueOf(strategy.toUpperCase().replace(" ", "_").replace("-", "_"));
        } catch (Exception e) {
            log.warn("Unknown modernization strategy: {}, defaulting to REFACTOR", strategy);
            return Assessment.ModernizationStrategy.REFACTOR;
        }
    }

    private Assessment.RiskLevel parseRiskLevelSafe(String riskLevel) {
        try {
            return Assessment.RiskLevel.valueOf(riskLevel.toUpperCase().replace(" ", "_"));
        } catch (Exception e) {
            log.warn("Unknown risk level: {}, defaulting to MEDIUM", riskLevel);
            return Assessment.RiskLevel.MEDIUM;
        }
    }
}