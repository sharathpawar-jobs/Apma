package com.modernize.platform.controller;

import com.modernize.platform.dto.TerraformGenerationResult;
import com.modernize.platform.service.TerraformService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@PreAuthorize("@rbac.canReadProject(#projectId.toString())")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/infrastructure")
@RequiredArgsConstructor
@Tag(name = "Infrastructure", description = "Terraform Deployment-Ready Package generation - APMA never deploys")
public class InfrastructureController {

    private final TerraformService terraformService;

    @PostMapping("/generate")
    @PreAuthorize("@rbac.canWriteProject(#projectId.toString())")
    @Operation(summary = "Generate a Deployment-Ready Terraform package (files, validation, security review) - does not deploy anything")
    public ResponseEntity<TerraformGenerationResult> generateInfrastructure(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(terraformService.generateTerraform(projectId, environment));
    }

    @GetMapping("/preview")
    @Operation(summary = "Preview the generated Deployment-Ready Terraform package")
    public ResponseEntity<TerraformGenerationResult> previewInfrastructure(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(terraformService.generateTerraform(projectId, environment));
    }

    @GetMapping("/terraform")
    @Operation(summary = "Get the generated Deployment-Ready Terraform package (alias for preview)")
    public ResponseEntity<TerraformGenerationResult> getTerraform(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(terraformService.generateTerraform(projectId, environment));
    }
}
