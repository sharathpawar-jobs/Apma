package com.apma.controller;

import com.apma.service.AssessmentService;
import com.apma.service.CostEstimationService;
import com.apma.service.TerraformGeneratorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
public class AssessmentController {

    private static final Logger log = LoggerFactory.getLogger(AssessmentController.class);
    private final AssessmentService assessmentService;
    private final CostEstimationService costEstimationService;
    private final TerraformGeneratorService terraformGeneratorService;

    public AssessmentController(AssessmentService assessmentService,
                                CostEstimationService costEstimationService,
                                TerraformGeneratorService terraformGeneratorService) {
        this.assessmentService = assessmentService;
        this.costEstimationService = costEstimationService;
        this.terraformGeneratorService = terraformGeneratorService;
    }

    /**
     * POST /api/v1/projects/{projectId}/assess
     * Triggers full AI assessment pipeline:
     *   1. AI Assessment (Bedrock)
     *   2. Cost Estimation
     *   3. Terraform Code Generation
     */
    @PostMapping("/assess")
    public ResponseEntity<Map<String, Object>> runFullAssessment(
            @PathVariable UUID projectId,
            @RequestBody Map<String, Object> analysisData) {

        log.info("Starting full assessment pipeline for project: {}", projectId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", projectId);
        result.put("status", "PROCESSING");

        try {
            // Step 1: AI Assessment
            log.info("[1/3] Running AI Assessment...");
            Map<String, Object> assessment = assessmentService.generateAssessment(analysisData);
            String assessmentContent = (String) assessment.get("assessment");
            result.put("assessment", assessment);

            // Step 2: Cost Estimation (uses assessment output)
            log.info("[2/3] Running Cost Estimation...");
            Map<String, Object> costEstimate = costEstimationService.estimateCosts(analysisData, assessmentContent);
            result.put("costEstimation", costEstimate);

            // Step 3: Terraform Generation (uses assessment output)
            log.info("[3/3] Generating Terraform Code...");
            Map<String, Object> terraform = terraformGeneratorService.generateTerraform(analysisData, assessmentContent);
            result.put("terraform", terraform);

            result.put("status", "COMPLETED");
            log.info("Full assessment pipeline completed for project: {}", projectId);

        } catch (Exception e) {
            log.error("Assessment pipeline failed: {}", e.getMessage(), e);
            result.put("status", "FAILED");
            result.put("error", e.getMessage());
            return ResponseEntity.status(500).body(result);
        }

        return ResponseEntity.ok(result);
    }

    /**
     * POST /api/v1/projects/{projectId}/assess/ai
     * Runs only the AI Assessment step.
     */
    @PostMapping("/assess/ai")
    public ResponseEntity<Map<String, Object>> runAiAssessment(
            @PathVariable UUID projectId,
            @RequestBody Map<String, Object> analysisData) {

        log.info("Running AI assessment only for project: {}", projectId);
        Map<String, Object> assessment = assessmentService.generateAssessment(analysisData);
        assessment.put("projectId", projectId);
        return ResponseEntity.ok(assessment);
    }

    /**
     * POST /api/v1/projects/{projectId}/assess/cost
     * Runs only Cost Estimation step.
     * Requires assessmentContent in request body.
     */
    @PostMapping("/assess/cost")
    public ResponseEntity<Map<String, Object>> runCostEstimation(
            @PathVariable UUID projectId,
            @RequestBody Map<String, Object> requestBody) {

        log.info("Running cost estimation for project: {}", projectId);

        @SuppressWarnings("unchecked")
        Map<String, Object> analysisData = (Map<String, Object>) requestBody.getOrDefault("analysisData", new HashMap<>());
        String assessmentContent = (String) requestBody.getOrDefault("assessmentContent", "");

        Map<String, Object> costEstimate = costEstimationService.estimateCosts(analysisData, assessmentContent);
        costEstimate.put("projectId", projectId);
        return ResponseEntity.ok(costEstimate);
    }

    /**
     * POST /api/v1/projects/{projectId}/assess/terraform
     * Runs only Terraform Generation step.
     * Requires assessmentContent in request body.
     */
    @PostMapping("/assess/terraform")
    public ResponseEntity<Map<String, Object>> runTerraformGeneration(
            @PathVariable UUID projectId,
            @RequestBody Map<String, Object> requestBody) {

        log.info("Generating Terraform for project: {}", projectId);

        @SuppressWarnings("unchecked")
        Map<String, Object> analysisData = (Map<String, Object>) requestBody.getOrDefault("analysisData", new HashMap<>());
        String assessmentContent = (String) requestBody.getOrDefault("assessmentContent", "");

        Map<String, Object> terraform = terraformGeneratorService.generateTerraform(analysisData, assessmentContent);
        terraform.put("projectId", projectId);
        return ResponseEntity.ok(terraform);
    }
}