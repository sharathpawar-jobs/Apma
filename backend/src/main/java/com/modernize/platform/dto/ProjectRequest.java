package com.modernize.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectRequest {

    @NotBlank(message = "Project name is required")
    private String name;

    private String description;

    @NotBlank(message = "Repository URL is required")
    @Pattern(regexp = "^(https?|git)://\\S+$|^git@\\S+:\\S+\\.git$",
             message = "Invalid repository URL format")
    private String repositoryUrl;

    private String branch;

    private String sourceTechnology;

    // ECS_FARGATE | EKS | LAMBDA - blank/null means "use the default"
    // (ECS_FARGATE) on create; ignored (left unchanged) on update unless set.
    private String targetPlatform;

    // Customer-supplied GitHub PAT for private repositories - required for
    // non-admin users cloning a private repo (admin/internal-testing
    // projects use the platform's shared token instead). Encrypted before
    // storage, never returned in any response, never logged. Blank/null on
    // update means "leave the stored credential unchanged".
    private String repositoryToken;
}
