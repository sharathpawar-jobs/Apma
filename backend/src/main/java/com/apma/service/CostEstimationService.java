package com.apma.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class CostEstimationService {

    private static final Logger log = LoggerFactory.getLogger(CostEstimationService.class);
    private final BedrockService bedrockService;

    public CostEstimationService(BedrockService bedrockService) {
        this.bedrockService = bedrockService;
    }

    /**
     * Generates AWS cost estimation based on the AI assessment output.
     * Estimates monthly costs for all recommended AWS services.
     */
    public Map<String, Object> estimateCosts(Map<String, Object> analysisData, String assessmentContent) {
        log.info("Generating AWS cost estimation...");

        String systemPrompt = buildCostSystemPrompt();
        String userPrompt = buildCostPrompt(analysisData, assessmentContent);

        BedrockService.BedrockResponse response = bedrockService.invokeModel(systemPrompt, userPrompt);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("costEstimation", response.getContent());
        result.put("inputTokens", response.getInputTokens());
        result.put("outputTokens", response.getOutputTokens());
        result.put("generatedAt", java.time.OffsetDateTime.now().toString());

        log.info("Cost estimation completed.");
        return result;
    }

    private String buildCostSystemPrompt() {
        return """
            You are an AWS Cost Optimization Specialist and FinOps expert.
            You provide detailed, realistic AWS cost estimations for application hosting.
            
            Your cost estimation must include:
            1. Service-by-service monthly cost breakdown (use current AWS pricing for ap-south-1)
            2. Environment breakdown (Dev, Staging, Production)
            3. Compute costs (ECS/EKS/Lambda/EC2)
            4. Database costs (RDS/Aurora/DynamoDB)
            5. Networking costs (ALB, NAT Gateway, CloudFront, Route 53)
            6. Storage costs (S3, EBS, EFS)
            7. Security & Monitoring (WAF, CloudWatch, GuardDuty, Secrets Manager)
            8. CI/CD costs (CodePipeline, CodeBuild, ECR)
            9. Total monthly estimate (Low / Medium / High tiers)
            10. Annual projection with Reserved Instance savings
            
            Format as Markdown with detailed tables.
            Use realistic AWS pricing for the ap-south-1 (Mumbai) region.
            Provide three tiers: Small (startup), Medium (growth), Large (enterprise).
            """;
    }

    private String buildCostPrompt(Map<String, Object> analysisData, String assessmentContent) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("## Application Profile\\n\\n");

        if (analysisData.containsKey("projectName"))
            prompt.append("**Project:** ").append(analysisData.get("projectName")).append("\\n");
        if (analysisData.containsKey("language"))
            prompt.append("**Language:** ").append(analysisData.get("language")).append("\\n");
        if (analysisData.containsKey("framework"))
            prompt.append("**Framework:** ").append(analysisData.get("framework")).append("\\n");
        if (analysisData.containsKey("totalLinesOfCode"))
            prompt.append("**LOC:** ").append(analysisData.get("totalLinesOfCode")).append("\\n");

        prompt.append("\\n## AI Assessment (Target Architecture)\\n\\n");
        if (assessmentContent != null && assessmentContent.length() > 3000) {
            prompt.append(assessmentContent.substring(0, 3000)).append("...\\n");
        } else if (assessmentContent != null) {
            prompt.append(assessmentContent).append("\\n");
        }

        prompt.append("\\n---\\n\\n");
        prompt.append("Based on the above assessment and recommended AWS architecture, ");
        prompt.append("provide a detailed monthly cost estimation for hosting this application on AWS (ap-south-1 region). ");
        prompt.append("Include all services needed: compute, database, networking, storage, security, monitoring, and CI/CD. ");
        prompt.append("Provide three pricing tiers (Small/Medium/Large) with assumptions for each.");

        return prompt.toString();
    }
}