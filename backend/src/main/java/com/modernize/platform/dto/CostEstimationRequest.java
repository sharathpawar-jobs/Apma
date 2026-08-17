package com.modernize.platform.dto;

// All-nullable parameter object for AWS cost estimation overrides. Absent
// fields fall back to CostEstimationService's environment-derived defaults
// (the same dev/staging/prod sizing the service always used) - every field
// here is an override of that default, not a required input. Only the
// fields relevant to the project's actual target platform are ever
// exposed by the frontend at once (see PlatformCatalog).
public record CostEstimationRequest(
        String region,
        String environment,
        Integer taskCount,
        String instanceType,
        Integer nodeCount,
        String dbInstanceClass,
        Boolean multiAz,
        Integer storageGb,
        Integer natGatewayCount,
        Long monthlyInvocations,
        Integer lambdaMemoryMb
) {
    public static CostEstimationRequest defaultFor(String region, String environment) {
        return new CostEstimationRequest(region, environment, null, null, null, null, null, null, null, null, null);
    }
}
