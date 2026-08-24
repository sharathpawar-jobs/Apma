package com.modernize.platform.dto;

import com.modernize.platform.model.Project;

// The authoritative target-infrastructure record for a project - the single
// source of truth Target Architecture, AWS Cost Estimation, Terraform
// Generation, the Executive Dashboard, and the downloadable Report all read
// from (see InfrastructureConfigService). Persisted as Project.infrastructureConfig.
//
// Database fields are ACU-based (dbMinCapacityAcu/dbMaxCapacityAcu/dbInstanceCount),
// not an RDS "instance class" - the only database module APMA generates
// (terraform-modules/aurora-postgresql) is Aurora Serverless v2, which has no
// instance-class concept. dbInstanceCount >= 2 is this platform's equivalent
// of "Multi-AZ" (matching the module's own HA behavior).
//
// s3StorageClass/s3StorageGb/ebsVolumeGb are Cost-Estimation inputs only in
// this pass - no Terraform module exposes a storage-class or volume-size
// variable today, so these do not affect generated Terraform (see
// TerraformService and the plan this was built from for the reasoning).
public record InfrastructureConfig(
        String region,
        // Compute
        Integer taskCount,
        String instanceType,
        Integer nodeCount,
        Integer autoScalingMin,
        Integer autoScalingMax,
        Long monthlyInvocations,
        Integer lambdaMemoryMb,
        Integer lambdaTimeoutSeconds,
        // Database (Aurora PostgreSQL Serverless v2)
        Double dbMinCapacityAcu,
        Double dbMaxCapacityAcu,
        Integer dbInstanceCount,
        Integer backupRetentionDays,
        // Storage (cost-estimation input only - see class comment)
        String s3StorageClass,
        Integer s3StorageGb,
        Integer ebsVolumeGb,
        // Networking
        Integer natGatewayCount,
        Boolean cloudfrontEnabled,
        Boolean wafEnabled,
        Boolean route53Enabled
) {
    private static final String DEFAULT_S3_STORAGE_CLASS = "STANDARD";

    // One seeded baseline per compute platform, replacing what used to be
    // scattered isProd/isStaging ternaries across CostEstimationService and
    // TerraformService. Deliberately "dev-sized but production-shaped" (HA
    // defaults on: 2 tasks/nodes, 1 NAT gateway, CloudFront on) so a project
    // that never touches the Infrastructure page still gets sane, non-trivial
    // Terraform and cost numbers.
    public static InfrastructureConfig defaultsFor(Project.ComputePlatform platform, String region) {
        return new InfrastructureConfig(
                region,
                platform == Project.ComputePlatform.LAMBDA ? null : 2,
                defaultInstanceType(platform),
                platform == Project.ComputePlatform.EKS ? 2 : null,
                2,
                6,
                1_000_000L,
                512,
                10,
                0.5,
                2.0,
                1,
                7,
                DEFAULT_S3_STORAGE_CLASS,
                20,
                20,
                1,
                true,
                false,
                false
        );
    }

    private static String defaultInstanceType(Project.ComputePlatform platform) {
        return switch (platform) {
            case ECS_EC2, EKS -> "t3.medium";
            case EC2 -> "t3.small";
            default -> null;
        };
    }

    // Applies a CostEstimationRequest's non-null fields as a one-off overlay
    // on top of this persisted config, for the "what if I bumped X" ephemeral
    // query case - never persisted. Absent (null) fields in the overlay keep
    // this config's saved value.
    public InfrastructureConfig withOverrides(CostEstimationRequest o) {
        if (o == null) return this;
        return new InfrastructureConfig(
                o.region() != null ? o.region() : region,
                o.taskCount() != null ? o.taskCount() : taskCount,
                o.instanceType() != null ? o.instanceType() : instanceType,
                o.nodeCount() != null ? o.nodeCount() : nodeCount,
                autoScalingMin,
                autoScalingMax,
                o.monthlyInvocations() != null ? o.monthlyInvocations() : monthlyInvocations,
                o.lambdaMemoryMb() != null ? o.lambdaMemoryMb() : lambdaMemoryMb,
                lambdaTimeoutSeconds,
                o.dbMinCapacityAcu() != null ? o.dbMinCapacityAcu() : dbMinCapacityAcu,
                o.dbMaxCapacityAcu() != null ? o.dbMaxCapacityAcu() : dbMaxCapacityAcu,
                o.dbInstanceCount() != null ? o.dbInstanceCount() : dbInstanceCount,
                backupRetentionDays,
                s3StorageClass,
                o.storageGb() != null ? o.storageGb() : s3StorageGb,
                ebsVolumeGb,
                o.natGatewayCount() != null ? o.natGatewayCount() : natGatewayCount,
                cloudfrontEnabled,
                wafEnabled,
                route53Enabled
        );
    }
}
