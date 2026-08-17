package com.modernize.platform.dto;

import java.util.List;
import java.util.Map;

// Everything APMA hands back for a generated "Deployment-Ready Package" -
// the Terraform files themselves plus static validation, a security review
// of the generated configuration, and an architecture-consistency note.
// APMA never executes any of this - see TerraformService.
public record TerraformGenerationResult(
        Map<String, String> files,
        int resourceCount,
        ValidationResult validation,
        List<SecurityFinding> securityFindings,
        boolean architectureConsistent,
        String architectureNote,
        List<String> recommendedServices,
        List<String> fixedCoreServices
) {
    public record ValidationResult(String status, List<ValidationCheck> checks, String disclaimer) {
    }

    public record ValidationCheck(String name, String status, String message) {
    }

    public record SecurityFinding(String file, String resource, String type, String severity, String message) {
    }
}
