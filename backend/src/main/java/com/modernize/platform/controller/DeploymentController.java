package com.modernize.platform.controller;

import com.modernize.platform.dto.DeploymentRequest;
import com.modernize.platform.dto.DeploymentResponse;
import com.modernize.platform.service.DeploymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/v1/deployments")
@RequiredArgsConstructor
@Tag(name = "Deployments", description = "Deployment management")
public class DeploymentController {

    private final DeploymentService deploymentService;

    @PostMapping
    @PreAuthorize("@rbac.canWriteProject(#request.projectId.toString())")
    @Operation(summary = "Create a new deployment")
    public ResponseEntity<DeploymentResponse> createDeployment(
            @Valid @RequestBody DeploymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(deploymentService.createDeployment(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get deployment by ID")
    public ResponseEntity<DeploymentResponse> getDeployment(@PathVariable UUID id) {
        // Ownership is checked in DeploymentService (the deployment's project
        // isn't known until it's loaded).
        return ResponseEntity.ok(deploymentService.getDeployment(id));
    }

    @GetMapping("/project/{projectId}")
    @PreAuthorize("@rbac.canReadProject(#projectId.toString())")
    @Operation(summary = "Get deployments for a project")
    public ResponseEntity<List<DeploymentResponse>> getDeploymentsByProject(
            @PathVariable UUID projectId) {
        return ResponseEntity.ok(deploymentService.getDeploymentsByProject(projectId));
    }

    @PostMapping("/{id}/apply")
    @Operation(summary = "Apply deployment (run terraform apply)")
    public ResponseEntity<DeploymentResponse> applyDeployment(@PathVariable UUID id) {
        // Ownership is checked in DeploymentService.
        return ResponseEntity.ok(deploymentService.applyDeployment(id));
    }
}
