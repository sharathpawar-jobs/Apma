package com.modernize.platform.dto;

import com.modernize.platform.model.Project;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectResponse {

    private UUID id;
    private String name;
    private String description;
    private String repositoryUrl;
    private String branch;
    private String status;
    private String sourceTechnology;
    private String targetPlatform;
    private String failureReason;
    private java.time.LocalDateTime terraformGeneratedAt;
    private Integer terraformResourceCount;
    private Boolean terraformValidated;
    private String ownerId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ProjectResponse fromEntity(Project project) {
        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .repositoryUrl(project.getRepositoryUrl())
                .branch(project.getBranch())
                .status(project.getStatus().name())
                .sourceTechnology(project.getSourceTechnology() != null
                        ? project.getSourceTechnology().name() : null)
                .targetPlatform(project.getTargetPlatform().name())
                .failureReason(project.getFailureReason())
                .terraformGeneratedAt(project.getTerraformGeneratedAt())
                .terraformResourceCount(project.getTerraformResourceCount())
                .terraformValidated(project.getTerraformValidated())
                .ownerId(project.getOwnerId())
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }
}
