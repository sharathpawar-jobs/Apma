package com.modernize.platform.controller;

import com.modernize.platform.dto.ProjectRequest;
import com.modernize.platform.dto.ProjectResponse;
import com.modernize.platform.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Project management endpoints")
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    @PreAuthorize("@rbac.canCreateProject()")
    @Operation(summary = "Create a new modernization project")
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody ProjectRequest request) {
        ProjectResponse response = projectService.createProject(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "List all projects accessible to the current user")
    public ResponseEntity<List<ProjectResponse>> getAllProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    @GetMapping("/{id}")
    @PreAuthorize("@rbac.canReadProject(#id.toString())")
    @Operation(summary = "Get project by ID")
    public ResponseEntity<ProjectResponse> getProject(@PathVariable UUID id) {
        return ResponseEntity.ok(projectService.getProject(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@rbac.canWriteProject(#id.toString())")
    @Operation(summary = "Update project")
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable UUID id,
            @Valid @RequestBody ProjectRequest request) {
        return ResponseEntity.ok(projectService.updateProject(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@rbac.canDeleteProject()")
    @Operation(summary = "Delete project")
    public ResponseEntity<Void> deleteProject(@PathVariable UUID id) {
        projectService.deleteProject(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/status")
    @PreAuthorize("@rbac.canReadProject(#id.toString())")
    @Operation(summary = "Get project pipeline status")
    public ResponseEntity<Map<String, Object>> getProjectStatus(@PathVariable UUID id) {
        ProjectResponse project = projectService.getProject(id);
        Map<String, Object> result = new HashMap<>();
        result.put("projectId", id);
        result.put("status", project.getStatus());
        result.put("updatedAt", project.getUpdatedAt());
        result.put("lastActivity", resolveLastActivity(project.getStatus()));
        return ResponseEntity.ok(result);
    }

    private String resolveLastActivity(String status) {
        return switch (status) {
            case "CREATED"   -> "Project created, starting pipeline...";
            case "CLONING"   -> "Cloning repository...";
            case "ANALYZING" -> "Analyzing codebase...";
            case "ANALYZED"  -> "Analysis complete";
            case "ASSESSING" -> "Running AI assessment...";
            case "ASSESSED"  -> "AI assessment complete";
            case "PLANNING"  -> "Generating infrastructure plan...";
            case "DEPLOYING" -> "Deploying to AWS...";
            case "DEPLOYED"  -> "Successfully deployed";
            case "FAILED"    -> "Pipeline failed";
            default          -> "Unknown state";
        };
    }
}