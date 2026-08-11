package com.modernize.platform.controller;

import com.modernize.platform.dto.AnalysisResponse;
import com.modernize.platform.dto.AssessmentResponse;
import com.modernize.platform.dto.ProjectResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.service.AIAssessmentService;
import com.modernize.platform.service.CostEstimationService;
import com.modernize.platform.service.ProjectService;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.repository.AnalysisResultRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@PreAuthorize("@rbac.canReadProject(#projectId.toString())")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Report generation")
public class ReportController {

    private final ProjectService projectService;
    private final AIAssessmentService aiAssessmentService;
    private final AnalysisResultRepository analysisResultRepository;
    private final CostEstimationService costEstimationService;

    @GetMapping("/summary")
    @Operation(summary = "Get project summary report")
    public ResponseEntity<Map<String, Object>> getSummaryReport(@PathVariable UUID projectId) {
        Map<String, Object> report = new HashMap<>();

        ProjectResponse project = projectService.getProject(projectId);
        report.put("project", project);

        AnalysisResult ar = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("AnalysisResult for project", projectId));
        report.put("analysis", AnalysisResponse.fromEntity(ar));

        try {
            AssessmentResponse assessment = aiAssessmentService.getLatestAssessment(projectId);
            report.put("assessment", assessment);
        } catch (ResourceNotFoundException e) {
            report.put("assessment", null);
        }

        report.put("generatedAt", LocalDateTime.now());
        return ResponseEntity.ok(report);
    }

    @GetMapping("/cost-estimation")
    @Operation(summary = "Get cost estimation report")
    public ResponseEntity<Map<String, Object>> getCostEstimation(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(costEstimationService.estimateCosts(projectId, environment));
    }

    @GetMapping("/migration-guide")
    @Operation(summary = "Get step-by-step migration guide")
    public ResponseEntity<Map<String, Object>> getMigrationGuide(@PathVariable UUID projectId) {
        return ResponseEntity.ok(costEstimationService.generateMigrationGuide(projectId));
    }
}
