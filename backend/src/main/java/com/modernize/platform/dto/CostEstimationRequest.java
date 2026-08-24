package com.modernize.platform.dto;

// All-nullable, ephemeral "what if" overlay for AWS cost estimation - every
// field here is a one-off override of the project's persisted
// InfrastructureConfig (see InfrastructureConfig.withOverrides), never
// itself persisted. Mirrors InfrastructureConfig's field shape 1:1 so
// overlaying is a straight per-field null-check, not a name/shape mapping.
public record CostEstimationRequest(
        String region,
        Integer taskCount,
        String instanceType,
        Integer nodeCount,
        Long monthlyInvocations,
        Integer lambdaMemoryMb,
        Double dbMinCapacityAcu,
        Double dbMaxCapacityAcu,
        Integer dbInstanceCount,
        Integer storageGb,
        Integer natGatewayCount
) {
    public static CostEstimationRequest none() {
        return new CostEstimationRequest(null, null, null, null, null, null, null, null, null, null, null);
    }
}
