package com.modernize.platform.controller;

import com.modernize.platform.dto.AnalysisResponse;
import com.modernize.platform.model.AnalysisResult;
import com.modernize.platform.repository.AnalysisResultRepository;
import com.modernize.platform.service.GitAnalyzerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@PreAuthorize("@rbac.canReadProject(#projectId.toString())")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/analysis")
@RequiredArgsConstructor
@Tag(name = "Analysis", description = "Repository analysis endpoints")
public class AnalysisController {

    private final AnalysisResultRepository analysisResultRepository;
    private final GitAnalyzerService gitAnalyzerService;

    @GetMapping
    @Operation(summary = "Get analysis results for a project")
    public ResponseEntity<List<AnalysisResponse>> getAnalysisResults(@PathVariable UUID projectId) {
        List<AnalysisResponse> results = analysisResultRepository
                .findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(AnalysisResponse::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    @GetMapping("/latest")
    @Operation(summary = "Get latest analysis result")
    public ResponseEntity<AnalysisResponse> getLatestAnalysis(@PathVariable UUID projectId) {
        AnalysisResult result = analysisResultRepository
                .findFirstByProjectIdOrderByCreatedAtDesc(projectId)
                .orElse(null);

        if (result == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(AnalysisResponse.fromEntity(result));
    }

    @PostMapping("/trigger")
    @PreAuthorize("@rbac.canWriteProject(#projectId.toString())")
    @Operation(summary = "Trigger re-analysis of the repository")
    public ResponseEntity<Void> triggerAnalysis(@PathVariable UUID projectId) {
        gitAnalyzerService.analyzeRepositoryAsync(projectId);
        return ResponseEntity.accepted().build();
    }
}
