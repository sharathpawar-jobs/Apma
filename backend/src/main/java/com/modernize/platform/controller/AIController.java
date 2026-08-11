package com.modernize.platform.controller;

import com.modernize.platform.dto.AssessmentResponse;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import com.modernize.platform.service.AIAssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@PreAuthorize("@rbac.canReadProject(#projectId.toString())")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/assessment")
@RequiredArgsConstructor
@Tag(name = "AI Assessment", description = "AI-powered modernization assessment")
public class AIController {

    private final AIAssessmentService aiAssessmentService;
    private final ProjectRepository projectRepository;

    @PostMapping("/generate")
    @PreAuthorize("@rbac.canWriteProject(#projectId.toString())")
    @Operation(summary = "Generate AI assessment for the project")
    public ResponseEntity<Void> generateAssessment(@PathVariable UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        if (project.getStatus() != Project.ProjectStatus.ANALYZED) {
            throw new IllegalStateException(
                "Project must be in ANALYZED status to trigger assessment. Current: "
                + project.getStatus());
        }

        aiAssessmentService.generateAssessmentAsync(projectId);
        return ResponseEntity.accepted().build();
    }

    @GetMapping
    @Operation(summary = "Get latest assessment")
    public ResponseEntity<AssessmentResponse> getAssessment(@PathVariable UUID projectId) {
        return ResponseEntity.ok(aiAssessmentService.getLatestAssessment(projectId));
    }
}
