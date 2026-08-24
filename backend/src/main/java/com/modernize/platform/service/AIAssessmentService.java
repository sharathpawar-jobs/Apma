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
import com.modernize.platform.util.RetryHelper;
import org.springframework.lang.Nullable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;
import software.amazon.awssdk.services.bedrockruntime.model.ThrottlingException;

import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AIAssessmentService {

    // The only AWS services TerraformService knows how to actually provision,
    // beyond the platform-driven compute layer (see PlatformCatalog) - this
    // set is now purely optional/auxiliary services, never compute. The
    // prompt constrains the model to select from exactly this list for
    // awsServicesRecommended - dynamism in *selection*, never in free-form
    // service naming, so Terraform generation can never drift from what the
    // assessment describes.
    private static final Set<String> KNOWN_AWS_SERVICES = Set.of(
            "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
            "S3", "CLOUDFRONT", "CLOUDWATCH", "SQS", "SNS", "EVENTBRIDGE",
            "STEP_FUNCTIONS", "LAMBDA", "DYNAMODB", "WAF", "KMS",
            "BEDROCK", "TEXTRACT", "COMPREHEND", "TRANSCRIBE");

    // Platform-agnostic supporting services every project gets regardless of
    // compute choice. Compute (ECS Fargate/ECS-EC2/EKS/Lambda/EC2) is
    // deliberately NOT part of this set - it's driven entirely by
    // Project.getTargetPlatform() via PlatformCatalog, never by the AI's
    // awsServicesRecommended list. See PlatformCatalog for the compute side.
    private static final Set<String> SUPPORTING_CORE_SERVICES = Set.of(
            "VPC", "AURORA_POSTGRESQL", "ELASTICACHE_REDIS",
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
            project.setFailureReason(null);
            projectRepository.save(project);

            Assessment assessment;
            if (bedrockConfig.isMockEnabled()) {
                assessment = generateMockAssessment(project, analysis);
            } else {
                assessment = invokeBedrockForAssessment(project, analysis);
            }

            // Best-effort second call for deep-dive content (per-candidate
            // microservices detail, code-quality findings, richer roadmap) -
            // isolated in its own try/catch so a failure here never fails the
            // base assessment above, which already succeeded and is the real
            // deliverable. Run synchronously here (not as a separate follow-up
            // async call) so both land together before the frontend's polling
            // ever observes this assessment - its refetchInterval stops the
            // instant any assessment data exists, so a later-arriving deep
            // call would otherwise never be seen.
            try {
                List<String> candidateNames = extractCandidateServiceNames(assessment);
                Map<String, Object> deepFindings = bedrockConfig.isMockEnabled()
                        ? generateMockDeepFindings(candidateNames)
                        : invokeBedrockForDeepFindings(project, analysis, candidateNames);
                assessment.setDeepFindings(deepFindings);
            } catch (Exception e) {
                log.warn("Deep-findings generation failed for project {} - base assessment still saved without it.",
                        projectId, e);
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
            project.setFailureReason(summarizeFailure(e));
            projectRepository.save(project);
        }
    }

    // Applies the configured Bedrock Guardrail (prompt-injection/jailbreak
    // detection - P1 fix) when one is configured; a no-op otherwise so the
    // app never hard-fails in an environment without a guardrail set up.
    private InvokeModelRequest.Builder withGuardrail(InvokeModelRequest.Builder builder) {
        if (bedrockConfig.isGuardrailConfigured()) {
            builder.guardrailIdentifier(bedrockConfig.getGuardrailId())
                    .guardrailVersion(bedrockConfig.getGuardrailVersion());
        }
        return builder;
    }

    // Only transient failures are worth retrying (P1 fix) - a throttling
    // response or a client-side network/timeout issue can legitimately
    // succeed on a retry; a validation or access-denied error will fail
    // identically every time, so retrying it would just add latency without
    // any chance of success.
    private static boolean isRetryableBedrockException(Exception e) {
        return e instanceof ThrottlingException || e instanceof SdkClientException;
    }

    // A safe, user-facing summary of a pipeline failure - never a raw stack
    // trace (could leak file paths/internals), truncated so a huge exception
    // message can't bloat the failure_reason column.
    private String summarizeFailure(Exception e) {
        String message = e.getMessage();
        String summary = (message == null || message.isBlank()) ? e.getClass().getSimpleName() : message;
        return summary.length() > 500 ? summary.substring(0, 500) + "..." : summary;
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

        InvokeModelRequest request = withGuardrail(InvokeModelRequest.builder()
                .modelId(bedrockConfig.getModelId())
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(requestBody)))
                .build();

        InvokeModelResponse response = RetryHelper.withRetry(3, Duration.ofSeconds(2),
                AIAssessmentService::isRetryableBedrockException,
                () -> bedrockRuntimeClient.invokeModel(request));
        String responseBody = response.body().asUtf8String();

        Map<String, Object> responseMap = objectMapper.readValue(responseBody, new TypeReference<>() {});
        List<Map<String, Object>> content = (List<Map<String, Object>>) responseMap.get("content");
        String aiResponse = (String) content.get(0).get("text");

        return parseAIResponse(aiResponse, project, analysis);
    }

    @SuppressWarnings("unchecked")
    private List<String> extractCandidateServiceNames(Assessment baseAssessment) {
        if (baseAssessment.getDetailedFindings() == null) return List.of();
        Object decomposition = baseAssessment.getDetailedFindings().get("microservicesDecomposition");
        if (!(decomposition instanceof Map)) return List.of();
        Object candidates = ((Map<String, Object>) decomposition).get("candidateServices");
        if (!(candidates instanceof List)) return List.of();
        return ((List<?>) candidates).stream().map(String::valueOf).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> invokeBedrockForDeepFindings(Project project, AnalysisResult analysis,
                                                               List<String> candidateServiceNames) throws Exception {
        String prompt = buildDeepFindingsPrompt(project, analysis, candidateServiceNames);

        String requestBody = objectMapper.writeValueAsString(Map.of(
                "anthropic_version", "bedrock-2023-05-31",
                "max_tokens", bedrockConfig.getDeepMaxTokens(),
                "temperature", bedrockConfig.getTemperature(),
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", prompt
                ))
        ));

        InvokeModelRequest request = withGuardrail(InvokeModelRequest.builder()
                .modelId(bedrockConfig.getModelId())
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(requestBody)))
                .build();

        InvokeModelResponse response = RetryHelper.withRetry(3, Duration.ofSeconds(2),
                AIAssessmentService::isRetryableBedrockException,
                () -> bedrockRuntimeClient.invokeModel(request));
        String responseBody = response.body().asUtf8String();

        Map<String, Object> responseMap = objectMapper.readValue(responseBody, new TypeReference<>() {});
        List<Map<String, Object>> content = (List<Map<String, Object>>) responseMap.get("content");
        String aiResponse = (String) content.get(0).get("text");

        return parseDeepFindingsResponse(aiResponse);
    }

    private String buildDeepFindingsPrompt(Project project, AnalysisResult analysis, List<String> candidateServiceNames) {
        String repositoryFacts = formatRepositoryFacts(analysis);
        String candidatesList = candidateServiceNames.isEmpty()
                ? "(none identified in the base assessment - if decomposition doesn't make sense for this "
                    + "app, return an empty microservicesCandidates array rather than inventing services)"
                : String.join(", ", candidateServiceNames);

        return String.format("""
                You are continuing a modernization assessment for the same application, elaborating on
                findings already established rather than starting over. Base every finding strictly on
                the evidence given below - do not assume infrastructure, tooling, or environments that
                are not present in the repository.

                ## Application Details
                - Name: %s
                - Primary Language: %s
                - Total Files: %d
                - Lines of Code: %d
                - Complexity Score: %.1f/10

                ## Repository Facts (computed deterministically - treat as ground truth)
                %s

                ## Candidate microservices already identified in the base assessment
                %s

                Elaborate on THESE SAME candidates - do not invent a different set or a different count.
                If none were identified above, return an empty microservicesCandidates array.

                ## Required Output (JSON format):
                {
                  "microservicesCandidates": [
                    {
                      "name": "must exactly match one of the candidate names above",
                      "businessCapability": "1 sentence - what business function this service owns",
                      "sourcePackages": ["package.name.suggestion"],
                      "dependencies": ["other candidate service names this one depends on, if any"],
                      "apis": ["representative endpoint paths this service would own, if determinable from repository facts"],
                      "databaseDependencies": ["tables/entities this service would own, if determinable"],
                      "couplingLevel": "LOW|MEDIUM|HIGH",
                      "complexity": "LOW|MEDIUM|HIGH",
                      "migrationPriority": "LOW|MEDIUM|HIGH"
                    }
                  ],
                  "codeQualityFindings": [
                    {
                      "category": "LARGE_CLASS|LARGE_METHOD|DUPLICATION|DEAD_CODE|TIGHT_COUPLING|DESIGN_PATTERN|TECH_DEBT",
                      "description": "1-2 sentences, specific to this codebase",
                      "location": "file or package if determinable from repository facts, otherwise 'general'",
                      "remediation": "1 sentence, actionable"
                    }
                  ],
                  "namingQualityFindings": [
                    {
                      "aspect": "CLASS_NAMING|METHOD_NAMING|PACKAGE_STRUCTURE|RESPONSIBILITY_COHESION",
                      "observation": "1-2 sentences, grounded in the repository facts above (class/package/controller counts, highest-complexity files) - do not invent specific identifier names you cannot see",
                      "recommendation": "1 sentence, actionable"
                    }
                  ],
                  "roadmapDetail": [
                    {
                      "phase": 1,
                      "name": "Assessment & Remediation",
                      "activities": ["specific activity", "..."],
                      "dependencies": ["what must complete first, or [] if none"],
                      "complexity": "LOW|MEDIUM|HIGH",
                      "risks": ["specific risk for this phase"],
                      "expectedOutcome": "1 sentence - what's true once this phase is done"
                    }
                  ]
                }

                Provide 3-5 codeQualityFindings grounded in the repository facts above (complexity
                score, class/method counts, test presence) - do not fabricate specific line numbers or
                file names that aren't evidenced by the facts given; use general locations like
                "controller layer" or "service layer" when a specific file isn't determinable.

                Provide 2-4 namingQualityFindings. You are given a deterministic Repository Complexity
                Score and its duplication/technical-debt/hotspot-file facts above as ground truth - do
                not recompute or contradict them. Your naming/architectural judgment should reason FROM
                them (e.g. reference the complexity band and hotspot files given above to explain why
                the package structure likely reflects accumulated technical debt rather than deliberate
                domain boundaries) rather than inventing specific class/method/variable names you
                cannot actually see in the facts given - keep observations at the level the evidence
                supports (package/module/layer), not fabricated identifiers.

                Provide exactly 5 roadmapDetail phases matching this order: (1) Assessment &
                Remediation, (2) Containerization, (3) Infrastructure Setup, (4) AWS Migration,
                (5) Optimization - elaborating each with activities/dependencies/complexity/risks
                specific to this application.

                Provide the response as valid JSON only - no prose before or after the JSON object.
                """,
                project.getName(),
                analysis.getPrimaryLanguage(),
                analysis.getTotalFiles(),
                analysis.getTotalLinesOfCode(),
                analysis.getComplexityScore(),
                repositoryFacts,
                candidatesList
        );
    }

    private Map<String, Object> parseDeepFindingsResponse(String aiResponse) throws Exception {
        String json = aiResponse;
        int fenceStart = aiResponse.indexOf("```json");
        if (fenceStart != -1) {
            String afterFence = aiResponse.substring(fenceStart + 7);
            int fenceEnd = afterFence.indexOf("```");
            json = fenceEnd != -1 ? afterFence.substring(0, fenceEnd) : afterFence;
        }

        Map<String, Object> parsed;
        try {
            parsed = objectMapper.readValue(json.trim(), new TypeReference<>() {});
        } catch (Exception e) {
            log.error("Failed to parse Bedrock deep-findings response as JSON. Raw response:\n{}", aiResponse);
            throw e;
        }

        Map<String, Object> deepFindings = new LinkedHashMap<>();
        deepFindings.put("microservicesCandidates",
                parseListOfMapsSafe(parsed.get("microservicesCandidates"), "microservicesCandidates"));
        deepFindings.put("codeQualityFindings",
                parseListOfMapsSafe(parsed.get("codeQualityFindings"), "codeQualityFindings"));
        deepFindings.put("namingQualityFindings",
                parseListOfMapsSafe(parsed.get("namingQualityFindings"), "namingQualityFindings"));
        deepFindings.put("roadmapDetail",
                parseListOfMapsSafe(parsed.get("roadmapDetail"), "roadmapDetail"));
        return deepFindings;
    }

    private Map<String, Object> generateMockDeepFindings(List<String> candidateServiceNames) {
        Map<String, Object> deepFindings = new LinkedHashMap<>();

        List<Map<String, Object>> candidates = new ArrayList<>();
        for (String name : candidateServiceNames) {
            Map<String, Object> candidate = new LinkedHashMap<>();
            candidate.put("name", name);
            candidate.put("businessCapability", "Mock data: owns the " + name.toLowerCase() + " domain.");
            candidate.put("sourcePackages", List.of("com.example." + name.toLowerCase().replace(" ", "")));
            candidate.put("dependencies", List.of());
            candidate.put("apis", List.of());
            candidate.put("databaseDependencies", List.of());
            candidate.put("couplingLevel", "MEDIUM");
            candidate.put("complexity", "MEDIUM");
            candidate.put("migrationPriority", "MEDIUM");
            candidates.add(candidate);
        }
        deepFindings.put("microservicesCandidates", candidates);

        deepFindings.put("codeQualityFindings", List.of(
                Map.of("category", "TECH_DEBT", "description", "Mock data: no major code smells flagged.",
                        "location", "general", "remediation", "Mock data: none required.")
        ));

        deepFindings.put("namingQualityFindings", List.of(
                Map.of("aspect", "PACKAGE_STRUCTURE", "observation", "Mock data: package structure not evaluated.",
                        "recommendation", "Mock data: none required.")
        ));

        deepFindings.put("roadmapDetail", List.of(
                Map.of("phase", 1, "name", "Assessment & Remediation",
                        "activities", List.of("Mock data: review findings"), "dependencies", List.of(),
                        "complexity", "LOW", "risks", List.of(), "expectedOutcome", "Mock data: findings addressed"),
                Map.of("phase", 2, "name", "Containerization",
                        "activities", List.of("Mock data: build Docker image"), "dependencies", List.of("Phase 1"),
                        "complexity", "MEDIUM", "risks", List.of(), "expectedOutcome", "Mock data: app containerized"),
                Map.of("phase", 3, "name", "Infrastructure Setup",
                        "activities", List.of("Mock data: provision AWS resources"), "dependencies", List.of("Phase 2"),
                        "complexity", "MEDIUM", "risks", List.of(), "expectedOutcome", "Mock data: infra ready"),
                Map.of("phase", 4, "name", "AWS Migration",
                        "activities", List.of("Mock data: migrate data and cut over"), "dependencies", List.of("Phase 3"),
                        "complexity", "HIGH", "risks", List.of(), "expectedOutcome", "Mock data: live on AWS"),
                Map.of("phase", 5, "name", "Optimization",
                        "activities", List.of("Mock data: tune cost and performance"), "dependencies", List.of("Phase 4"),
                        "complexity", "LOW", "risks", List.of(), "expectedOutcome", "Mock data: optimized")
        ));

        return deepFindings;
    }

    private String buildAssessmentPrompt(Project project, AnalysisResult analysis) {
        String repositoryFacts = formatRepositoryFacts(analysis);
        PlatformCatalog.PlatformInfo platformInfo = PlatformCatalog.get(project.getTargetPlatform());

        return String.format("""
                You are an expert AWS cloud architect specializing in application modernization,
                applying the AWS Well-Architected Framework's six pillars: Operational Excellence,
                Security, Reliability, Performance Efficiency, Cost Optimization, and Sustainability.

                Analyze the following legacy application and provide a modernization assessment.
                Base every finding strictly on the evidence given below - do not assume
                infrastructure, tooling, or environments that are not present in the repository.

                The target infrastructure that will actually be provisioned (via generated Terraform)
                has two parts, so ground your reasoning in both rather than proposing something
                different. The supporting core is always the same regardless of platform choice:
                Aurora PostgreSQL (Serverless v2) for the database with credentials in Secrets Manager,
                ElastiCache Redis for caching, S3 for object storage, CloudFront as the CDN, and
                CloudWatch dashboards/alarms for monitoring - all running in a private VPC across
                multiple Availability Zones. The compute layer is driven entirely by the customer's
                actual platform selection for this migration: %s. Every field below - especially
                targetArchitecture.compute and kubernetesAssessment - must describe this actual
                compute layer, not a generic assumption. Beyond this core, you may additionally
                recommend other AWS services ONLY from the closed list given in awsServicesRecommended
                below, and only when the repository gives concrete evidence supporting them - each
                additional service you add will actually be provisioned by generated Terraform, so an
                unjustified addition produces real unused infrastructure.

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
                    Multi-AZ Aurora and a compute layer distributed across AZs improves Reliability, why
                    private subnets plus Secrets Manager improves Security, why the compute layer's
                    autoscaling improves both Performance Efficiency and Cost Optimization, why CloudWatch
                    dashboards/alarms support Operational Excellence. Also name 1-2 concrete risk factors specific to THIS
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
                    "compute": "%s",
                    "database": "Aurora PostgreSQL (Serverless v2)",
                    "cache": "ElastiCache Redis",
                    "storage": "S3",
                    "cdn": "CloudFront",
                    "monitoring": "CloudWatch",
                    "networking": "%s"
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
                    "reasoning": "1-2 sentences evaluating %s specifically for this application (the
                      customer has already chosen this as their target compute/orchestration
                      platform) - cite the complexity/API-surface/coupling facts above to explain
                      why it's a good fit, or what would need to change if it isn't. Do not propose
                      or discuss a different platform - the choice is already made."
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
                  "awsServicesRecommended": ["VPC","AURORA_POSTGRESQL","ELASTICACHE_REDIS","S3","CLOUDFRONT","CLOUDWATCH"]
                }

                Provide 6-8 recommendations in total, and make sure across all of them you cover at
                least five of the six Well-Architected pillars (Operational Excellence, Security,
                Reliability, Performance Efficiency, Cost Optimization, Sustainability) - not just
                cost and containerization.

                Provide 4-6 migrationPhases that respect real infrastructure dependencies, in this
                order: (1) prepare the application for the selected compute layer, (2) provision the
                target infrastructure (VPC/networking/compute) BEFORE any phase that migrates data
                into it - you cannot migrate
                a database into infrastructure that doesn't exist yet, (3) migrate the database into
                the now-provisioned Aurora instance, (4) wire up CI/CD and observability, (5) test,
                (6) cut over traffic gradually. Merge or split these where it makes sense for THIS
                application's size/complexity, but never place a data-migration or cutover phase
                before the infrastructure phase it depends on. Phase durations should sum to
                approximately estimatedEffortWeeks.

                awsServicesRecommended is a closed enum - it MUST always contain exactly these 6 core
                support values: VPC, AURORA_POSTGRESQL, ELASTICACHE_REDIS, S3, CLOUDFRONT, CLOUDWATCH.
                (Compute - ECS/EKS/Lambda/EC2 - is driven entirely by the customer's platform selection
                described above, never by this list - do not include ECS_FARGATE, ALB, or EKS here.)
                You MAY additionally include any of: SQS, SNS, EVENTBRIDGE, STEP_FUNCTIONS, LAMBDA,
                DYNAMODB, WAF, KMS, BEDROCK, TEXTRACT, COMPREHEND, TRANSCRIBE - but ONLY when the
                repository facts or a specific recommendation above justifies it. LAMBDA here means an
                auxiliary serverless function alongside the selected compute platform (e.g. an async
                worker next to an ECS app) - if the selected platform above is already AWS Lambda,
                do not also include LAMBDA here, that would be redundant with the platform itself.
                Never invent a service name outside this exact list; anything else will be silently
                discarded. If you include BEDROCK, TEXTRACT, COMPREHEND, or TRANSCRIBE here, there
                must be a matching entry in aiModernizationOpportunities explaining why.
                aiModernizationOpportunities should be an empty array if nothing in the codebase
                genuinely supports any of these - do not force a recommendation to fill the array.

                Provide the assessment as valid JSON only - no prose before or after the JSON object.
                """,
                platformInfo.promptGuidance(),
                project.getName(),
                analysis.getPrimaryLanguage(),
                analysis.getTotalFiles(),
                analysis.getTotalLinesOfCode(),
                analysis.getComplexityScore(),
                analysis.getDatabaseType(),
                analysis.getHasTests(),
                analysis.getFrameworksDetected(),
                repositoryFacts,
                platformInfo.targetArchitectureCompute(),
                platformInfo.targetArchitectureNetworking(),
                platformInfo.displayLabel()
        );
    }

    // File paths originate from the customer's own repository (P1 fix) - an
    // attacker who controls a filename could otherwise inject prompt
    // instructions or control characters directly into the Bedrock prompt.
    // Strips control characters, collapses to a single line, and caps length
    // so one crafted filename can't manipulate the prompt or blow up its size.
    private static String sanitizeForPrompt(String value) {
        if (value == null) return "";
        String sanitized = value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return sanitized.length() > 200 ? sanitized.substring(0, 200) + "..." : sanitized;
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
                sb.append("  - ").append(sanitizeForPrompt(String.valueOf(f.get("file")))).append(":").append(f.get("line"))
                        .append(" - ").append(f.get("type"))
                        .append(" (confidence: ").append(f.get("confidence")).append(")\n");
                shown++;
            }
        }

        appendComplexityFacts(inventory, sb);
        return sb.toString();
    }

    // repositoryInventory.complexityAnalysis was stored as a real
    // RepositoryComplexityResult object at write time, but a Map<String,Object>
    // JSON-round-trip through Hibernate's jsonb column type when re-loaded from
    // the database in a later request - handle both shapes rather than assume
    // one, since which one this method sees depends on whether the same
    // AnalysisResult instance is still in-memory from GitAnalyzerService.
    @SuppressWarnings("unchecked")
    private void appendComplexityFacts(Map<String, Object> inventory, StringBuilder sb) {
        Object raw = inventory.get("complexityAnalysis");
        Double score;
        String band;
        Double duplicationPercent;
        List<String> topHotspotFiles;
        long todoMarkerCount;

        if (raw instanceof com.modernize.platform.dto.RepositoryComplexityResult result) {
            score = result.repositoryComplexityScore();
            band = result.band();
            duplicationPercent = result.componentScores().get("duplication");
            topHotspotFiles = result.hotspots().stream()
                    .limit(3).map(com.modernize.platform.dto.RepositoryComplexityResult.ComplexityHotspot::filePath).toList();
            todoMarkerCount = result.findings().stream().filter(f -> "TODO_MARKER".equals(f.category())).count();
        } else if (raw instanceof Map<?, ?> map) {
            Map<String, Object> resultMap = (Map<String, Object>) map;
            score = resultMap.get("repositoryComplexityScore") instanceof Number n ? n.doubleValue() : null;
            band = String.valueOf(resultMap.get("band"));
            Object componentScores = resultMap.get("componentScores");
            duplicationPercent = componentScores instanceof Map<?, ?> cs && cs.get("duplication") instanceof Number n
                    ? n.doubleValue() : null;
            List<Map<String, Object>> hotspots = (List<Map<String, Object>>) resultMap.getOrDefault("hotspots", List.of());
            topHotspotFiles = hotspots.stream().limit(3)
                    .map(h -> String.valueOf(h.get("filePath"))).toList();
            List<Map<String, Object>> findingsList = (List<Map<String, Object>>) resultMap.getOrDefault("findings", List.of());
            todoMarkerCount = findingsList.stream().filter(f -> "TODO_MARKER".equals(f.get("category"))).count();
        } else {
            sb.append("- Repository Complexity Score: not available for this analysis.\n");
            return;
        }

        if (score == null) {
            sb.append("- Repository Complexity Score: not available for this analysis.\n");
            return;
        }
        sb.append("- Repository Complexity Score (deterministic, 0-100): ").append(String.format("%.1f", score))
                .append(" (").append(band).append(")");
        if (duplicationPercent != null) {
            sb.append(", duplication: ").append(String.format("%.1f", duplicationPercent)).append("%");
        }
        sb.append(", TODO/FIXME/HACK markers: ").append(todoMarkerCount).append("\n");
        if (!topHotspotFiles.isEmpty()) {
            sb.append("- Highest-complexity files: ").append(String.join(", ", topHotspotFiles)).append("\n");
        }
    }

    // Two additional Executive Dashboard scores, computed deterministically in
    // Java rather than asked of Bedrock - the existing 8000-token output schema
    // is already at 97% of the model's cap, so nothing new is added to what
    // Bedrock is asked to generate. Applied to both the real and mock paths so
    // they're always present together with the other 9 scores.
    @SuppressWarnings("unchecked")
    private Map<String, Object> computeDeterministicScores(AnalysisResult analysis) {
        Map<String, Object> scores = new LinkedHashMap<>();
        Map<String, Object> pattern = analysis.getArchitecturePattern();
        Map<String, Object> inventory = pattern != null
                ? (Map<String, Object>) pattern.get("repositoryInventory") : null;

        if (inventory != null && inventory.get("dependencyRiskScore") instanceof Number riskScore) {
            int health = 100 - riskScore.intValue();
            scores.put("dependencyHealthScore", Math.max(0, Math.min(100, health)));
        }

        int apiScore = 0;
        if (inventory != null) {
            Object endpointCountObj = inventory.get("apiEndpointCount");
            int endpointCount = endpointCountObj instanceof Number n ? n.intValue() : 0;
            if (endpointCount > 0) apiScore += 30;
            if (Boolean.TRUE.equals(inventory.get("hasOpenApiSpec"))) apiScore += 40;
        }
        if (hasVersionedApiPaths(analysis)) apiScore += 30;
        scores.put("apiMaturityScore", Math.min(100, apiScore));

        return scores;
    }

    private static final Pattern API_VERSION_PATH_PATTERN = Pattern.compile("/v\\d+/");

    private boolean hasVersionedApiPaths(AnalysisResult analysis) {
        List<Map<String, String>> endpoints = analysis.getApiEndpoints();
        if (endpoints == null) return false;
        return endpoints.stream().anyMatch(e -> {
            String path = e.get("path");
            return path != null && API_VERSION_PATH_PATTERN.matcher(path).find();
        });
    }

    private Assessment parseAIResponse(String aiResponse, Project project, AnalysisResult analysis) throws Exception {
        // Extract JSON from response
        String json = aiResponse;
        int fenceStart = aiResponse.indexOf("```json");
        if (fenceStart != -1) {
            String afterFence = aiResponse.substring(fenceStart + 7);
            int fenceEnd = afterFence.indexOf("```");
            json = fenceEnd != -1 ? afterFence.substring(0, fenceEnd) : afterFence;
        }

        Map<String, Object> parsed;
        try {
            parsed = objectMapper.readValue(json.trim(), new TypeReference<>() {});
        } catch (Exception e) {
            // Almost always means the response was truncated (hit max-tokens) or the
            // model didn't follow the JSON-only instruction - log the raw response so
            // a future occurrence is actually diagnosable instead of just "FAILED".
            log.error("Failed to parse Bedrock assessment response as JSON. Raw response:\n{}", aiResponse);
            throw e;
        }

        Map<String, Object> scores = parseMapSafe(parsed.get("scores"), "scores");
        scores.putAll(computeDeterministicScores(analysis));

        Map<String, Object> targetArchitecture = parseMapSafe(parsed.get("targetArchitecture"), "targetArchitecture");
        normalizeTargetArchitecture(targetArchitecture, project.getTargetPlatform());

        Assessment assessment = Assessment.builder()
                .project(project)
                .modernizationStrategy(parseStrategySafe((String) parsed.get("modernizationStrategy")))
                .readinessScore(parseReadinessScoreSafe(parsed.get("readinessScore")))
                .estimatedEffortWeeks(parseEstimatedEffortWeeksSafe(parsed.get("estimatedEffortWeeks")))
                .riskLevel(parseRiskLevelSafe((String) parsed.get("riskLevel")))
                .summary((String) parsed.get("summary"))
                .targetArchitecture(targetArchitecture)
                .migrationPhases(parseListOfMapsSafe(parsed.get("migrationPhases"), "migrationPhases"))
                .scores(scores)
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

    // Force-overwrites compute/networking with PlatformCatalog's authoritative
    // values regardless of what the model returned. Prompt instructions alone
    // are never a 100% guarantee - this makes "AI describes a different
    // platform than what was selected" structurally impossible for this
    // field, the same way ArchitectureDiagram.tsx no longer trusts this
    // string on the frontend either.
    private void normalizeTargetArchitecture(Map<String, Object> targetArchitecture, Project.ComputePlatform platform) {
        PlatformCatalog.PlatformInfo info = PlatformCatalog.get(platform);
        targetArchitecture.put("compute", info.targetArchitectureCompute());
        targetArchitecture.put("networking", info.targetArchitectureNetworking());
    }

    private Assessment generateMockAssessment(Project project, AnalysisResult analysis) {
        PlatformCatalog.PlatformInfo platformInfo = PlatformCatalog.get(project.getTargetPlatform());
        Map<String, Object> mockScores = new LinkedHashMap<>(Map.of(
                "overallModernizationScore", 68,
                "microservicesReadiness", 55,
                "containerizationReadiness", 72,
                "kubernetesReadiness", 60,
                "securityScore", 64,
                "codeQualityScore", 70,
                "devOpsReadiness", 50,
                "iacReadiness", 45,
                "cloudNativeReadiness", 58
        ));
        mockScores.putAll(computeDeterministicScores(analysis));

        Assessment assessment = Assessment.builder()
                .project(project)
                .modernizationStrategy(Assessment.ModernizationStrategy.REFACTOR)
                .readinessScore(72.5)
                .estimatedEffortWeeks(12)
                .riskLevel(Assessment.RiskLevel.MEDIUM)
                .summary("Application is suitable for modernization using a refactoring strategy. "
                        + "The codebase has moderate complexity and can be incrementally migrated to "
                        + "a modernized architecture on " + platformInfo.displayLabel() + ".")
                .targetArchitecture(Map.of(
                        "compute", platformInfo.targetArchitectureCompute(),
                        "database", "Aurora PostgreSQL",
                        "cache", "ElastiCache Redis",
                        "storage", "S3",
                        "loadBalancer", platformInfo.usesAlb() ? "Application Load Balancer" : "Amazon API Gateway",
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
                .scores(mockScores)
                .detailedFindings(mockDetailedFindings(project))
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

        // microservicesDecomposition.candidateServices is otherwise a raw,
        // unvalidated passthrough - if the model ever omits it (or returns a
        // differently-shaped object), the frontend's unconditional .map()
        // over it throws "Cannot read properties of undefined (reading
        // 'map')" and the whole results page fails to render. Normalize it
        // here so a malformed response degrades to "no candidates shown"
        // instead of crashing the page.
        if (details.get("microservicesDecomposition") instanceof Map<?, ?> decomposition
                && !(decomposition.get("candidateServices") instanceof List)) {
            Map<String, Object> normalized = new LinkedHashMap<>((Map<String, Object>) decomposition);
            normalized.put("candidateServices", List.of());
            details.put("microservicesDecomposition", normalized);
            log.warn("Assessment response's microservicesDecomposition was missing a valid candidateServices list - defaulted to empty");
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
        // The supporting core is always actually provisioned regardless of
        // what the model returned, so it must always be reflected here too.
        validated.addAll(SUPPORTING_CORE_SERVICES);
        details.put("awsServicesRecommended", new ArrayList<>(validated));

        return details;
    }

    private Map<String, Object> mockDetailedFindings(Project project) {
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
        details.put("kubernetesAssessment", Map.of("reasoning",
                "Mock data: " + PlatformCatalog.get(project.getTargetPlatform()).displayLabel()
                        + " is a reasonable fit for this workload's scale."));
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
        details.put("awsServicesRecommended", new ArrayList<>(SUPPORTING_CORE_SERVICES));
        return details;
    }

    private double parseReadinessScoreSafe(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        log.warn("Missing or invalid readinessScore in assessment response, defaulting to 50.0");
        return 50.0;
    }

    private int parseEstimatedEffortWeeksSafe(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        log.warn("Missing or invalid estimatedEffortWeeks in assessment response, defaulting to 8");
        return 8;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMapSafe(Object value, String fieldName) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        log.warn("Missing or invalid {} in assessment response, defaulting to empty map", fieldName);
        return new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseListOfMapsSafe(Object value, String fieldName) {
        if (value instanceof List) {
            return (List<Map<String, Object>>) value;
        }
        log.warn("Missing or invalid {} in assessment response, defaulting to empty list", fieldName);
        return new ArrayList<>();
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