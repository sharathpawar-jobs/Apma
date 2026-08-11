package com.apma.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AssessmentService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentService.class);
    private final BedrockService bedrockService;
    private final ObjectMapper objectMapper;

    public AssessmentService(BedrockService bedrockService, ObjectMapper objectMapper) {
        this.bedrockService = bedrockService;
        this.objectMapper = objectMapper;
    }

    /**
     * Generates a full modernization assessment from repository analysis data.
     */
    public Map<String, Object> generateAssessment(Map<String, Object> analysisData) {
        log.info("Starting AI assessment for project...");

        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildAssessmentPrompt(analysisData);

        BedrockService.BedrockResponse response = bedrockService.invokeModel(systemPrompt, userPrompt);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("assessment", response.getContent());
        result.put("inputTokens", response.getInputTokens());
        result.put("outputTokens", response.getOutputTokens());
        result.put("modelId", "anthropic.claude-3-sonnet-20240229-v1:0");
        result.put("generatedAt", java.time.OffsetDateTime.now().toString());

        log.info("AI assessment completed. Tokens used: input={}, output={}",
                response.getInputTokens(), response.getOutputTokens());

        return result;
    }

    private String buildSystemPrompt() {
        return """
            You are a Principal AWS Solutions Architect specializing in application modernization.
            You produce professional, detailed modernization assessments for enterprise applications.
            
            Your assessment must include:
            1. Executive Summary
            2. Current Architecture Analysis
            3. Technology Stack Assessment (with risk ratings)
            4. Modernization Recommendations (prioritized)
            5. Target AWS Architecture (specific services)
            6. Migration Strategy (phased approach)
            7. Risk Assessment (with mitigations)
            
            Format your response in clean Markdown with tables where appropriate.
            Be specific about AWS services — name exact services, not generic categories.
            Provide actionable recommendations with effort estimates.
            """;
    }

    private String buildAssessmentPrompt(Map<String, Object> analysisData) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("## Repository Analysis Data\\n\\n");

        if (analysisData.containsKey("projectName"))
            prompt.append("**Project:** ").append(analysisData.get("projectName")).append("\\n");
        if (analysisData.containsKey("repositoryUrl"))
            prompt.append("**Repository:** ").append(analysisData.get("repositoryUrl")).append("\\n");
        if (analysisData.containsKey("language"))
            prompt.append("**Primary Language:** ").append(analysisData.get("language")).append("\\n");
        if (analysisData.containsKey("framework"))
            prompt.append("**Framework:** ").append(analysisData.get("framework")).append("\\n");
        if (analysisData.containsKey("totalFiles"))
            prompt.append("**Total Files:** ").append(analysisData.get("totalFiles")).append("\\n");
        if (analysisData.containsKey("totalLinesOfCode"))
            prompt.append("**Lines of Code:** ").append(analysisData.get("totalLinesOfCode")).append("\\n");

        if (analysisData.containsKey("fileBreakdown")) {
            prompt.append("\\n### File Breakdown\\n");
            Object breakdown = analysisData.get("fileBreakdown");
            if (breakdown instanceof Map) {
                ((Map<?, ?>) breakdown).forEach((ext, count) ->
                        prompt.append("- ").append(ext).append(": ").append(count).append(" files\\n"));
            }
        }

        if (analysisData.containsKey("dependencies")) {
            prompt.append("\\n### Dependencies\\n");
            Object deps = analysisData.get("dependencies");
            if (deps instanceof List) {
                ((List<?>) deps).forEach(dep -> prompt.append("- ").append(dep).append("\\n"));
            }
        }

        if (analysisData.containsKey("codePatterns")) {
            prompt.append("\\n### Detected Patterns\\n");
            Object patterns = analysisData.get("codePatterns");
            if (patterns instanceof List) {
                ((List<?>) patterns).forEach(p -> prompt.append("- ").append(p).append("\\n"));
            }
        }

        prompt.append("\\n---\\n\\n");
        prompt.append("Based on the above analysis, provide a comprehensive modernization assessment. ");
        prompt.append("Recommend the optimal AWS target architecture with specific services, ");
        prompt.append("migration strategy, effort estimation, and risk assessment.");

        return prompt.toString();
    }
}