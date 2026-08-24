package com.modernize.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modernize.platform.dto.InfrastructureConfig;
import com.modernize.platform.exception.ResourceNotFoundException;
import com.modernize.platform.model.Project;
import com.modernize.platform.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

// Owns the one persisted, authoritative InfrastructureConfig per project
// (Project.infrastructureConfig) - the single source of truth Target
// Architecture, AWS Cost Estimation, Terraform Generation, the Executive
// Dashboard, and the downloadable Report all read from. Stored as a plain
// Map<String,Object> jsonb column (matching every other flexible-schema
// column in this codebase - AnalysisResult.languageBreakdown/dependencies/
// architecturePattern, Assessment.detailedFindings/deepFindings) and
// converted to/from the typed InfrastructureConfig record at this service
// boundary via ObjectMapper, rather than mapping the record directly - kept
// consistent with the established pattern instead of introducing a new one.
@Service
@RequiredArgsConstructor
public class InfrastructureConfigService {

    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    // Returns the persisted config, merged over InfrastructureConfig.defaultsFor(...)
    // so a project that never saved a config (or one saved before a new field
    // existed) never surfaces null for a field its callers expect.
    public InfrastructureConfig getConfig(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        InfrastructureConfig defaults = InfrastructureConfig.defaultsFor(
                project.getTargetPlatform(), RegionPricingCatalog.DEFAULT_REGION);

        Map<String, Object> saved = project.getInfrastructureConfig();
        if (saved == null || saved.isEmpty()) {
            return defaults;
        }

        InfrastructureConfig persisted = objectMapper.convertValue(saved, InfrastructureConfig.class);
        return mergeOverDefaults(persisted, defaults);
    }

    public InfrastructureConfig updateConfig(UUID projectId, InfrastructureConfig incoming) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        InfrastructureConfig defaults = InfrastructureConfig.defaultsFor(
                project.getTargetPlatform(), RegionPricingCatalog.DEFAULT_REGION);
        InfrastructureConfig merged = mergeOverDefaults(incoming, defaults);
        validate(merged);

        Map<String, Object> asMap = objectMapper.convertValue(merged, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
        });
        project.setInfrastructureConfig(asMap);
        projectRepository.save(project);
        return merged;
    }

    private void validate(InfrastructureConfig config) {
        if (config.autoScalingMin() != null && config.autoScalingMax() != null
                && config.autoScalingMin() > config.autoScalingMax()) {
            throw new IllegalStateException("autoScalingMin cannot be greater than autoScalingMax");
        }
        if (config.dbMinCapacityAcu() != null && config.dbMaxCapacityAcu() != null
                && config.dbMinCapacityAcu() > config.dbMaxCapacityAcu()) {
            throw new IllegalStateException("dbMinCapacityAcu cannot be greater than dbMaxCapacityAcu");
        }
        if (negative(config.taskCount()) || negative(config.nodeCount()) || negative(config.natGatewayCount())
                || negative(config.dbInstanceCount()) || negative(config.s3StorageGb()) || negative(config.ebsVolumeGb())
                || negative(config.backupRetentionDays()) || negative(config.autoScalingMin())
                || negative(config.autoScalingMax()) || negative(config.lambdaMemoryMb())
                || negative(config.lambdaTimeoutSeconds())) {
            throw new IllegalStateException("Infrastructure configuration counts/sizes cannot be negative");
        }
    }

    private boolean negative(Integer value) {
        return value != null && value < 0;
    }

    // A partial update (a form only submitting the fields the user touched)
    // should never blank out everything else back to platform defaults - so
    // any null field in `incoming` falls back to the value already on record
    // (represented here by `defaults`, since getConfig() already merges the
    // persisted value over defaults before this is ever called for an update).
    private InfrastructureConfig mergeOverDefaults(InfrastructureConfig incoming, InfrastructureConfig defaults) {
        return new InfrastructureConfig(
                incoming.region() != null ? incoming.region() : defaults.region(),
                incoming.taskCount() != null ? incoming.taskCount() : defaults.taskCount(),
                incoming.instanceType() != null ? incoming.instanceType() : defaults.instanceType(),
                incoming.nodeCount() != null ? incoming.nodeCount() : defaults.nodeCount(),
                incoming.autoScalingMin() != null ? incoming.autoScalingMin() : defaults.autoScalingMin(),
                incoming.autoScalingMax() != null ? incoming.autoScalingMax() : defaults.autoScalingMax(),
                incoming.monthlyInvocations() != null ? incoming.monthlyInvocations() : defaults.monthlyInvocations(),
                incoming.lambdaMemoryMb() != null ? incoming.lambdaMemoryMb() : defaults.lambdaMemoryMb(),
                incoming.lambdaTimeoutSeconds() != null ? incoming.lambdaTimeoutSeconds() : defaults.lambdaTimeoutSeconds(),
                incoming.dbMinCapacityAcu() != null ? incoming.dbMinCapacityAcu() : defaults.dbMinCapacityAcu(),
                incoming.dbMaxCapacityAcu() != null ? incoming.dbMaxCapacityAcu() : defaults.dbMaxCapacityAcu(),
                incoming.dbInstanceCount() != null ? incoming.dbInstanceCount() : defaults.dbInstanceCount(),
                incoming.backupRetentionDays() != null ? incoming.backupRetentionDays() : defaults.backupRetentionDays(),
                incoming.s3StorageClass() != null ? incoming.s3StorageClass() : defaults.s3StorageClass(),
                incoming.s3StorageGb() != null ? incoming.s3StorageGb() : defaults.s3StorageGb(),
                incoming.ebsVolumeGb() != null ? incoming.ebsVolumeGb() : defaults.ebsVolumeGb(),
                incoming.natGatewayCount() != null ? incoming.natGatewayCount() : defaults.natGatewayCount(),
                incoming.cloudfrontEnabled() != null ? incoming.cloudfrontEnabled() : defaults.cloudfrontEnabled(),
                incoming.wafEnabled() != null ? incoming.wafEnabled() : defaults.wafEnabled(),
                incoming.route53Enabled() != null ? incoming.route53Enabled() : defaults.route53Enabled()
        );
    }
}
