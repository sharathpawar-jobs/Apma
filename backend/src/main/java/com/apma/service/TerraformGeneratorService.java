package com.apma.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class TerraformGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(TerraformGeneratorService.class);
    private final BedrockService bedrockService;

    public TerraformGeneratorService(BedrockService bedrockService) {
        this.bedrockService = bedrockService;
    }

    /**
     * Generates Terraform code for the recommended AWS architecture.
     * Produces modular .tf files for each service layer.
     */
    public Map<String, Object> generateTerraform(Map<String, Object> analysisData, String assessmentContent) {
        log.info("Generating Terraform code for target architecture...");

        String systemPrompt = buildTerraformSystemPrompt();
        String userPrompt = buildTerraformPrompt(analysisData, assessmentContent);

        BedrockService.BedrockResponse response = bedrockService.invokeModel(systemPrompt, userPrompt);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("terraformCode", response.getContent());
        result.put("inputTokens", response.getInputTokens());
        result.put("outputTokens", response.getOutputTokens());
        result.put("generatedAt", java.time.OffsetDateTime.now().toString());

        log.info("Terraform generation completed.");
        return result;
    }

    private String buildTerraformSystemPrompt() {
        return """
            You are a Senior DevOps/Infrastructure Engineer specializing in Terraform and AWS.
            You produce production-ready, modular Terraform code following best practices.
            
            Requirements:
            1. Generate COMPLETE, RUNNABLE Terraform code (not pseudo-code)
            2. Use Terraform AWS provider ~> 5.0
            3. Modular structure with separate files:
               - main.tf (provider, backend config)
               - variables.tf (all input variables with descriptions and defaults)
               - vpc.tf (VPC, subnets, route tables, NAT gateway)
               - ecs.tf or eks.tf (compute layer)
               - rds.tf (database layer)
               - alb.tf (load balancer)
               - s3.tf (storage)
               - cloudfront.tf (CDN if needed)
               - security.tf (security groups, WAF, IAM roles)
               - monitoring.tf (CloudWatch alarms, dashboards)
               - outputs.tf (all output values)
               - terraform.tfvars (example values)
            4. Use data sources where appropriate
            5. Tag all resources consistently
            6. Use remote state (S3 + DynamoDB)
            7. Include comments explaining each resource
            8. Follow AWS Well-Architected Framework principles
            
            Format: Output each file with a clear header like:
            `hcl
            # === FILE: main.tf ===
            ...code...
            `
            
            Make the code production-ready for ap-south-1 region.
            """;
    }

    private String buildTerraformPrompt(Map<String, Object> analysisData, String assessmentContent) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("## Application to Modernize\\n\\n");

        if (analysisData.containsKey("projectName"))
            prompt.append("**Project:** ").append(analysisData.get("projectName")).append("\\n");
        if (analysisData.containsKey("language"))
            prompt.append("**Language:** ").append(analysisData.get("language")).append("\\n");
        if (analysisData.containsKey("framework"))
            prompt.append("**Framework:** ").append(analysisData.get("framework")).append("\\n");

        prompt.append("\\n## Target Architecture (from AI Assessment)\\n\\n");
        if (assessmentContent != null && assessmentContent.length() > 3000) {
            prompt.append(assessmentContent.substring(0, 3000)).append("...\\n");
        } else if (assessmentContent != null) {
            prompt.append(assessmentContent).append("\\n");
        }

        prompt.append("\\n---\\n\\n");
        prompt.append("Generate complete, production-ready Terraform code to provision the recommended AWS architecture. ");
        prompt.append("Region: ap-south-1. Environment: dev (with variables to switch to staging/prod). ");
        prompt.append("Include ALL services mentioned in the assessment: compute, database, networking, security, monitoring. ");
        prompt.append("Use modular file structure. Code must be directly runnable with 'terraform init && terraform apply'.");

        return prompt.toString();
    }
}