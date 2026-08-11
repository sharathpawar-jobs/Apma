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
}
