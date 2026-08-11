package com.modernize.platform.dto;

import com.modernize.platform.model.Deployment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeploymentResponse {

    private UUID id;
    private UUID projectId;
    private String status;
    private String environment;
    private Map<String, Object> resourceOutputs;
    private Map<String, Object> deployedServices;
    private String ecsClusterArn;
    private String albDnsName;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private String initiatedBy;
    private LocalDateTime createdAt;

    public static DeploymentResponse fromEntity(Deployment deployment) {
        return DeploymentResponse.builder()
                .id(deployment.getId())
                .projectId(deployment.getProject().getId())
                .status(deployment.getStatus().name())
                .environment(deployment.getEnvironment())
                .resourceOutputs(deployment.getResourceOutputs())
                .deployedServices(deployment.getDeployedServices())
                .ecsClusterArn(deployment.getEcsClusterArn())
                .albDnsName(deployment.getAlbDnsName())
                .startedAt(deployment.getStartedAt())
                .completedAt(deployment.getCompletedAt())
                .errorMessage(deployment.getErrorMessage())
                .initiatedBy(deployment.getInitiatedBy())
                .createdAt(deployment.getCreatedAt())
                .build();
    }
}
