package com.modernize.platform.controller;

import com.modernize.platform.service.TerraformService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@PreAuthorize("@rbac.canReadProject(#projectId.toString())")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/infrastructure")
@RequiredArgsConstructor
@Tag(name = "Infrastructure", description = "Terraform infrastructure generation")
public class InfrastructureController {

    private final TerraformService terraformService;

    @PostMapping("/generate")
    @PreAuthorize("@rbac.canWriteProject(#projectId.toString())")
    @Operation(summary = "Generate Terraform configuration")
    public ResponseEntity<Map<String, String>> generateInfrastructure(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        Map<String, String> terraformFiles = terraformService.generateTerraform(projectId, environment);
        return ResponseEntity.ok(terraformFiles);
    }

    @GetMapping("/preview")
    @Operation(summary = "Preview generated Terraform configuration")
    public ResponseEntity<Map<String, String>> previewInfrastructure(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(terraformService.generateTerraform(projectId, environment));
    }

    @GetMapping("/terraform")
    @Operation(summary = "Get Terraform configuration (alias for preview)")
    public ResponseEntity<Map<String, String>> getTerraform(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "dev") String environment) {
        return ResponseEntity.ok(terraformService.generateTerraform(projectId, environment));
    }
}
